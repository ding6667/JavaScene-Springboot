package com.amlve.teach.ppt.layout;

import com.amlve.teach.ppt.model.draw.DrawOp;
import com.amlve.teach.ppt.model.draw.ImageOp;
import com.amlve.teach.ppt.model.draw.RectOp;
import com.amlve.teach.ppt.model.draw.TextOp;
import com.amlve.teach.ppt.theme.ThemeToken;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.List;

/**
 * 唯一生成背景/页脚/页码的地方（两阶段组装的阶段 2）。
 * 绘制顺序固定：底色（纯色/渐变）→ 背景图 → 内容 → 页脚页码。
 * fit 在服务端折算成最终矩形，渲染两端只认 x/y/w/h。
 */
@Component
public class PageDecorator {

    /** 背景最先：纯色或渐变 + 可选背景图 */
    public List<DrawOp> background(ThemeToken theme) {
        List<DrawOp> ops = backgroundBase(theme);
        ThemeToken.BgImage bg = theme.getBgImage();
        if (bg != null) {
            ops.add(buildImageOp(bg));
        }
        return ops;
    }

    /** 仅底色（不含背景图）；供需要单独拼装的场景复用 */
    public List<DrawOp> backgroundBase(ThemeToken theme) {
        List<DrawOp> ops = new ArrayList<>();
        if (theme.getGradient() != null) {
            ThemeToken.BgGradient gradient = theme.getGradient();
            ops.add(RectOp.gradient(0, 0, LayoutSpec.CANVAS_W, LayoutSpec.CANVAS_H,
                    gradient.from(), gradientVector(gradient)));
        } else {
            ops.add(RectOp.of(0, 0, LayoutSpec.CANVAS_W, LayoutSpec.CANVAS_H, theme.color("bg")));
        }
        return ops;
    }

    private ImageOp buildImageOp(ThemeToken.BgImage bg) {
        String fit = bg.fitOrDefault();
        double opacity = bg.opacityOrDefault();
        if ("CONTAIN".equals(fit) && bg.width() != null && bg.height() != null
                && bg.width() > 0 && bg.height() > 0) {
            double ratio = (double) bg.width() / bg.height();
            double w = LayoutSpec.CANVAS_W;
            double h = w / ratio;
            if (h > LayoutSpec.CANVAS_H) {
                h = LayoutSpec.CANVAS_H;
                w = h * ratio;
            }
            double x = (LayoutSpec.CANVAS_W - w) / 2;
            double y = (LayoutSpec.CANVAS_H - h) / 2;
            return new ImageOp(x, y, w, h, bg.drawSrc(), opacity);
        }
        // COVER / FILL / 尺寸缺失：铺满画布（COVER 用 16:9 裁剪变体，FILL 拉伸原图）
        return new ImageOp(0, 0, LayoutSpec.CANVAS_W, LayoutSpec.CANVAS_H, bg.drawSrc(), opacity);
    }

    /** 页脚/页码最后。showPageNo=false 的页不绘制页码，但仍计入 N */
    public List<DrawOp> foreground(String footer, boolean showPageNo, int pageNo, int total, ThemeToken theme) {
        List<DrawOp> ops = new ArrayList<>();
        if (StringUtils.hasText(footer)) {
            ops.add(TextOp.single(LayoutSpec.MARGIN_X, LayoutSpec.FOOTER_Y, 600, LayoutSpec.FOOTER_H,
                    footer, LayoutSpec.FOOTER_SIZE, theme.color("textMuted")));
        }
        if (showPageNo) {
            ops.add(TextOp.single(LayoutSpec.PAGE_NO_RIGHT - 160, LayoutSpec.FOOTER_Y, 160, LayoutSpec.FOOTER_H,
                    pageNo + " / " + total, LayoutSpec.FOOTER_SIZE, theme.color("textMuted"))
                    .withAlign(TextOp.Align.RIGHT));
        }
        return ops;
    }

    /**
     * CSS 角度 → 渐变向量：0deg 向上、90deg 向右（屏幕坐标 y 向下）。
     * 渐变线过画布中心，长度 = |w·sinθ| + |h·cosθ|。
     */
    private RectOp.Gradient gradientVector(ThemeToken.BgGradient gradient) {
        double theta = Math.toRadians(gradient.angleDeg());
        double dx = Math.sin(theta);
        double dy = -Math.cos(theta);
        double length = Math.abs(LayoutSpec.CANVAS_W * dx) + Math.abs(LayoutSpec.CANVAS_H * dy);
        double cx = LayoutSpec.CANVAS_W / 2;
        double cy = LayoutSpec.CANVAS_H / 2;
        return new RectOp.Gradient(
                cx - dx * length / 2, cy - dy * length / 2,
                cx + dx * length / 2, cy + dy * length / 2,
                gradient.to());
    }
}
