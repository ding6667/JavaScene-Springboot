package com.amlve.teach.ppt.asset;

import com.amlve.common.exception.BusinessException;
import com.amlve.teach.config.TeachPptProperties;
import com.amlve.teach.config.TempProperties;
import com.amlve.teach.dto.response.DeckPreviewResponse;
import com.amlve.teach.mapper.TeachPptThemeMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageInputStream;
import javax.imageio.stream.ImageOutputStream;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 主题背景图资产：上传校验/重编码/16:9 裁剪变体/鉴权读取/孤儿清理。
 * 存储形态收敛在本类（本期 local：{temp.commonFile}/{assetsDir}/），
 * 将来切共享卷或对象存储只改这里；资产的逻辑引用 asset:{assetId}@{variant} 不变。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ThemeAssetService {

    /** 资产文件名白名单：UUID v4 + png/jpg */
    private static final Pattern ASSET_ID = Pattern.compile(
            "^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}\\.(png|jpg|jpeg)$");
    /** DrawOp 逻辑引用：asset:{assetId}@origin|cover，origin 可省略 */
    private static final Pattern SRC = Pattern.compile("^asset:([^@]+?)(?:@(origin|cover))?$");
    private static final Pattern COVER_FILE = Pattern.compile(
            "^([0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12})-16x9\\.jpg$");

    private final TeachPptProperties properties;

    private final TempProperties tempProperties;

    private final TeachPptThemeMapper teachPptThemeMapper;

    /** 上传限流：每教师 10 秒最多 5 次（应用内，多实例为每实例限额） */
    private final Map<Long, Deque<Long>> uploadWindows = new ConcurrentHashMap<>();

    /** 资产像素尺寸缓存（避免每次预览都读文件头） */
    private final Map<String, int[]> dimensionCache = new ConcurrentHashMap<>();

    public record UploadResult(String assetId, int width, int height, long size,
                               String contentType, String url, String coverUrl) {}

    // ==================== 上传 ====================

    public UploadResult upload(MultipartFile file, Long teacherId) {
        checkRateLimit(teacherId);
        if (file == null || file.isEmpty()) {
            throw invalid("请选择要上传的图片");
        }
        if (file.getSize() > properties.getTheme().getBgMaxBytes()) {
            throw invalid("图片不能超过 " + (properties.getTheme().getBgMaxBytes() / 1024 / 1024) + "MB");
        }
        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (IOException e) {
            throw invalid("图片读取失败，请重试");
        }
        ImageMeta meta = probe(bytes);
        if (meta == null) {
            throw invalid("仅支持 PNG / JPEG 图片");
        }
        if (meta.width() < properties.getTheme().getBgMinWidth()
                || meta.height() < properties.getTheme().getBgMinHeight()) {
            throw invalid("图片尺寸过小，至少 " + properties.getTheme().getBgMinWidth()
                    + "×" + properties.getTheme().getBgMinHeight());
        }
        if (meta.width() > 4096 || meta.height() > 4096) {
            throw invalid("图片像素过大，单边不能超过 4096");
        }
        BufferedImage image;
        try {
            image = ImageIO.read(new ByteArrayInputStream(bytes));
        } catch (IOException e) {
            throw invalid("图片解码失败，请更换文件");
        }
        if (image == null) {
            throw invalid("仅支持 PNG / JPEG 图片");
        }

        boolean png = "png".equals(meta.format());
        BufferedImage origin = scaleDown(image, properties.getTheme().getBgMaxSide());
        byte[] originBytes = encode(origin, png ? "png" : "jpg");
        String uuid = UUID.randomUUID().toString();
        String assetId = uuid + (png ? ".png" : ".jpg");
        writeAtomic(originPath(assetId), originBytes);

        // 16:9 封面变体：原图比例已接近 16:9 则不生成（读取时回退原图）
        boolean near169 = Math.abs((double) origin.getWidth() / origin.getHeight() - 16.0 / 9) < 0.01;
        if (!near169) {
            BufferedImage cover = centerCrop169(origin);
            cover = scaleDown(cover, properties.getTheme().getBgMaxSide());
            writeAtomic(coverPath(assetId), encode(cover, "jpg"));
        }
        dimensionCache.put(assetId, new int[]{origin.getWidth(), origin.getHeight()});
        log.info("主题背景图上传成功: teacherId={}, assetId={}, {}x{}", teacherId, assetId,
                origin.getWidth(), origin.getHeight());
        return new UploadResult(assetId, origin.getWidth(), origin.getHeight(), originBytes.length,
                png ? "image/png" : "image/jpeg",
                "/api/teach/ppt/theme/bg/" + assetId + "?variant=origin",
                near169 ? "/api/teach/ppt/theme/bg/" + assetId + "?variant=origin"
                        : "/api/teach/ppt/theme/bg/" + assetId + "?variant=cover");
    }

    // ==================== 读取 ====================

    public boolean exists(String assetId) {
        return assetId != null && ASSET_ID.matcher(assetId).matches() && Files.exists(originPath(assetId));
    }

    /** 读取资产字节；cover 变体缺失时回退 origin；路径非法/不存在返回 null */
    public byte[] read(String assetId, String variant) {
        Path path = resolveReadPath(assetId, variant);
        if (path == null) {
            return null;
        }
        try {
            return Files.readAllBytes(path);
        } catch (IOException e) {
            return null;
        }
    }

    public String contentType(String assetId, String variant) {
        Path path = resolveReadPath(assetId, variant);
        if (path == null) {
            return "application/octet-stream";
        }
        String name = path.getFileName().toString().toLowerCase(java.util.Locale.ROOT);
        return name.endsWith(".png") ? "image/png" : "image/jpeg";
    }

    public static boolean isAssetRef(String src) {
        return src != null && src.startsWith("asset:");
    }

    /** DrawOp src → 字节；非 asset 引用或缺失返回 null */
    public byte[] readBySrc(String src) {
        ParsedAsset parsed = parse(src);
        return parsed == null ? null : read(parsed.assetId(), parsed.variant());
    }

    /** 资产元信息（预览响应用）；缺失返回 null */
    public DeckPreviewResponse.AssetRef describe(String src) {
        ParsedAsset parsed = parse(src);
        if (parsed == null || !exists(parsed.assetId())) {
            return null;
        }
        int[] dim = dimensions(parsed.assetId());
        DeckPreviewResponse.AssetRef ref = new DeckPreviewResponse.AssetRef();
        ref.setSrc(src);
        ref.setUrl("/api/teach/ppt/theme/bg/" + parsed.assetId() + "?variant=" + parsed.variant());
        ref.setWidth(dim[0]);
        ref.setHeight(dim[1]);
        ref.setContentType(contentType(parsed.assetId(), parsed.variant()));
        return ref;
    }

    public int[] dimensions(String assetId) {
        return dimensionCache.computeIfAbsent(assetId, id -> {
            try (InputStream in = Files.newInputStream(originPath(id))) {
                BufferedImage image = ImageIO.read(in);
                return image == null ? new int[]{1920, 1080} : new int[]{image.getWidth(), image.getHeight()};
            } catch (Exception e) {
                return new int[]{1920, 1080};
            }
        });
    }

    // ==================== 孤儿清理 ====================

    /** 未被主题引用且 mtime 超过 24 小时的文件（含 cover 变体）逐小时清理 */
    @Scheduled(fixedDelay = 3_600_000L, initialDelay = 600_000L)
    public void cleanupOrphans() {
        if (!properties.getTheme().isOrphanCleanupEnabled()) {
            return;
        }
        Path dir = assetsRoot();
        if (!Files.isDirectory(dir)) {
            return;
        }
        Set<String> referenced = new HashSet<>();
        try {
            for (String assetId : teachPptThemeMapper.selectReferencedBgImages()) {
                if (assetId != null && !assetId.isBlank()) {
                    referenced.add(baseUuid(assetId));
                }
            }
        } catch (Exception e) {
            log.warn("孤儿资产清理跳过：读取引用失败: {}", e.getMessage());
            return;
        }
        Instant cutoff = Instant.now().minus(24, ChronoUnit.HOURS);
        int deleted = 0;
        try (var stream = Files.list(dir)) {
            for (Path file : (Iterable<Path>) stream::iterator) {
                if (!Files.isRegularFile(file) || Files.isSymbolicLink(file)) {
                    continue;
                }
                String uuid = baseUuid(file.getFileName().toString());
                if (uuid == null || referenced.contains(uuid)) {
                    continue;
                }
                try {
                    if (Files.getLastModifiedTime(file).toInstant().isBefore(cutoff)) {
                        Files.deleteIfExists(file);
                        deleted++;
                    }
                } catch (IOException ignored) {
                    // 单个文件失败不影响清理
                }
            }
        } catch (IOException e) {
            log.warn("孤儿资产清理失败: {}", e.getMessage());
        }
        if (deleted > 0) {
            log.info("主题背景图孤儿清理：删除 {} 个未引用文件", deleted);
        }
    }

    // ==================== 内部工具 ====================

    private record ImageMeta(int width, int height, String format) {}

    private record ParsedAsset(String assetId, String variant) {}

    private ParsedAsset parse(String src) {
        if (src == null) {
            return null;
        }
        Matcher m = SRC.matcher(src.trim());
        if (!m.matches()) {
            return null;
        }
        String assetId = m.group(1);
        if (!ASSET_ID.matcher(assetId).matches()) {
            return null;
        }
        return new ParsedAsset(assetId, m.group(2) == null ? "origin" : m.group(2));
    }

    private ImageMeta probe(byte[] bytes) {
        try (ImageInputStream iis = ImageIO.createImageInputStream(new ByteArrayInputStream(bytes))) {
            Iterator<ImageReader> readers = ImageIO.getImageReaders(iis);
            if (!readers.hasNext()) {
                return null;
            }
            ImageReader reader = readers.next();
            reader.setInput(iis, true, true);
            String format = reader.getFormatName().toLowerCase(java.util.Locale.ROOT);
            if (!"png".equals(format) && !"jpeg".equals(format) && !"jpg".equals(format)) {
                return null;
            }
            return new ImageMeta(reader.getWidth(0), reader.getHeight(0), "jpeg".equals(format) ? "jpg" : format);
        } catch (Exception e) {
            return null;
        }
    }

    private BufferedImage scaleDown(BufferedImage image, int maxSide) {
        int w = image.getWidth();
        int h = image.getHeight();
        int side = Math.max(w, h);
        if (side <= maxSide) {
            return image;
        }
        double ratio = (double) maxSide / side;
        int nw = Math.max(1, (int) Math.round(w * ratio));
        int nh = Math.max(1, (int) Math.round(h * ratio));
        BufferedImage scaled = new BufferedImage(nw, nh,
                image.getType() == BufferedImage.TYPE_CUSTOM ? BufferedImage.TYPE_INT_RGB : image.getType());
        Graphics2D g = scaled.createGraphics();
        g.setRenderingHint(java.awt.RenderingHints.KEY_INTERPOLATION,
                java.awt.RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.drawImage(image, 0, 0, nw, nh, null);
        g.dispose();
        return scaled;
    }

    private BufferedImage centerCrop169(BufferedImage image) {
        int w = image.getWidth();
        int h = image.getHeight();
        int targetH = (int) Math.round(w * 9.0 / 16);
        if (targetH <= h) {
            int y = (h - targetH) / 2;
            return image.getSubimage(0, y, w, targetH);
        }
        int targetW = (int) Math.round(h * 16.0 / 9);
        int x = (w - targetW) / 2;
        return image.getSubimage(x, 0, targetW, h);
    }

    private byte[] encode(BufferedImage image, String format) {
        try {
            if ("png".equals(format)) {
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                ImageIO.write(image, "png", out);
                return out.toByteArray();
            }
            // JDK 的 JPEG writer 不能直接写带 alpha 的图（抛 Bogus input colorspace），先合成到白底 RGB
            BufferedImage rgb = toRgb(image);
            ImageWriter writer = ImageIO.getImageWritersByFormatName("jpg").next();
            ImageWriteParam param = writer.getDefaultWriteParam();
            param.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
            param.setCompressionQuality(0.85f);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            try (ImageOutputStream ios = ImageIO.createImageOutputStream(out)) {
                writer.setOutput(ios);
                writer.write(null, new IIOImage(rgb, null, null), param);
            } finally {
                writer.dispose();
            }
            return out.toByteArray();
        } catch (IOException e) {
            log.warn("背景图编码失败: format={}, imageType={}, err={}", format, image.getType(), e.getMessage());
            throw invalid("图片处理失败，请重试");
        }
    }

    /** 带 alpha 的图合成到白底 RGB（JPEG 不支持透明通道） */
    private BufferedImage toRgb(BufferedImage image) {
        if (image.getType() == BufferedImage.TYPE_INT_RGB || image.getType() == BufferedImage.TYPE_INT_BGR) {
            return image;
        }
        BufferedImage rgb = new BufferedImage(image.getWidth(), image.getHeight(), BufferedImage.TYPE_INT_RGB);
        Graphics2D g = rgb.createGraphics();
        g.setColor(java.awt.Color.WHITE);
        g.fillRect(0, 0, image.getWidth(), image.getHeight());
        g.drawImage(image, 0, 0, null);
        g.dispose();
        return rgb;
    }

    private void writeAtomic(Path target, byte[] bytes) {
        try {
            Files.createDirectories(target.getParent());
            Path tmp = target.resolveSibling(target.getFileName() + ".tmp");
            Files.write(tmp, bytes);
            try {
                Files.move(tmp, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (java.nio.file.AtomicMoveNotSupportedException e) {
                Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException e) {
            throw invalid("图片保存失败，请重试");
        }
    }

    private Path assetsRoot() {
        return Paths.get(tempProperties.getCommonFile(), properties.getTheme().getAssetsDir())
                .toAbsolutePath().normalize();
    }

    private Path originPath(String assetId) {
        return assetsRoot().resolve(assetId);
    }

    private Path coverPath(String assetId) {
        String uuid = assetId.substring(0, assetId.lastIndexOf('.'));
        return assetsRoot().resolve(uuid + "-16x9.jpg");
    }

    /** 读取路径：白名单 + normalize 前缀 + 符号链接三重校验；cover 缺失回退 origin */
    private Path resolveReadPath(String assetId, String variant) {
        if (assetId == null || !ASSET_ID.matcher(assetId).matches()) {
            return null;
        }
        Path root = assetsRoot();
        Path target = "cover".equals(variant) ? coverPath(assetId) : originPath(assetId);
        target = target.normalize();
        if (!target.startsWith(root)) {
            return null;
        }
        try {
            if (Files.isSymbolicLink(target)) {
                return null;
            }
            if (!Files.exists(target) && "cover".equals(variant)) {
                target = originPath(assetId);
                if (Files.isSymbolicLink(target) || !Files.exists(target)) {
                    return null;
                }
            }
            return Files.exists(target) ? target : null;
        } catch (Exception e) {
            return null;
        }
    }

    private String baseUuid(String fileName) {
        Matcher cover = COVER_FILE.matcher(fileName);
        if (cover.matches()) {
            return cover.group(1);
        }
        Matcher asset = ASSET_ID.matcher(fileName);
        if (asset.matches()) {
            return fileName.substring(0, fileName.lastIndexOf('.'));
        }
        return null;
    }

    private void checkRateLimit(Long teacherId) {
        long now = System.currentTimeMillis();
        Deque<Long> window = uploadWindows.computeIfAbsent(teacherId, k -> new ArrayDeque<>());
        synchronized (window) {
            while (!window.isEmpty() && now - window.peekFirst() > 10_000) {
                window.pollFirst();
            }
            if (window.size() >= 5) {
                throw invalid("上传过于频繁，请 10 秒后再试");
            }
            window.addLast(now);
        }
    }

    private BusinessException invalid(String message) {
        return new BusinessException(com.amlve.common.constant.ErrorCodeConstant.PPT_THEME_BG_IMAGE_INVALID, message);
    }
}
