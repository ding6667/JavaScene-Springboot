package com.amlve.teach.ppt.render;

import com.amlve.teach.ppt.asset.ThemeAssetService;
import com.amlve.teach.ppt.layout.AssembledDeck;
import com.amlve.teach.ppt.model.draw.DrawOp;
import com.amlve.teach.ppt.model.draw.ImageOp;
import com.amlve.teach.ppt.model.draw.RectOp;
import com.amlve.teach.ppt.model.draw.TextOp;
import com.amlve.teach.ppt.model.draw.TextRun;
import com.amlve.teach.ppt.theme.ThemeToken;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.poi.sl.usermodel.PictureData;
import org.apache.poi.sl.usermodel.Placeholder;
import org.apache.poi.sl.usermodel.ShapeType;
import org.apache.poi.sl.usermodel.TextShape;
import org.apache.poi.sl.usermodel.VerticalAlignment;
import org.apache.poi.xslf.usermodel.XMLSlideShow;
import org.apache.poi.xslf.usermodel.XSLFAutoShape;
import org.apache.poi.xslf.usermodel.XSLFNotes;
import org.apache.poi.xslf.usermodel.XSLFPictureData;
import org.apache.poi.xslf.usermodel.XSLFPictureShape;
import org.apache.poi.xslf.usermodel.XSLFSlide;
import org.apache.poi.xslf.usermodel.XSLFTextBox;
import org.apache.poi.xslf.usermodel.XSLFTextParagraph;
import org.apache.poi.xslf.usermodel.XSLFTextRun;
import org.apache.poi.xslf.usermodel.XSLFTextShape;
import org.openxmlformats.schemas.drawingml.x2006.main.CTGeomGuide;
import org.openxmlformats.schemas.drawingml.x2006.main.CTGeomGuideList;
import org.openxmlformats.schemas.drawingml.x2006.main.CTGradientFillProperties;
import org.openxmlformats.schemas.drawingml.x2006.main.CTGradientStop;
import org.openxmlformats.schemas.drawingml.x2006.main.CTLinearShadeProperties;
import org.openxmlformats.schemas.drawingml.x2006.main.CTPresetGeometry2D;
import org.openxmlformats.schemas.drawingml.x2006.main.CTShapeProperties;
import org.openxmlformats.schemas.presentationml.x2006.main.CTShape;
import org.springframework.stereotype.Component;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.geom.Rectangle2D;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * DrawOp → POI XSLF。画布 960×540pt（Dimension 单位即 pt，无需换算）。
 * 文本框内边距清零 + 关闭自动缩放，保证与预览同一份几何。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class OoxmlPainter {

    private final ThemeAssetService themeAssetService;

    public XMLSlideShow paint(AssembledDeck deck, ThemeToken theme) {
        XMLSlideShow ppt = new XMLSlideShow();
        ppt.setPageSize(new Dimension(960, 540));
        List<XSLFSlide> slides = new ArrayList<>();
        // 同一张背景图在 20 页里只 addPicture 一次
        Map<String, XSLFPictureData> pictureCache = new HashMap<>();
        for (List<DrawOp> ops : deck.pages()) {
            XSLFSlide slide = ppt.createSlide();
            slides.add(slide);
            for (DrawOp op : ops) {
                switch (op) {
                    case RectOp rect -> paintRect(slide, rect, theme);
                    case TextOp text -> paintText(slide, text, theme);
                    case ImageOp image -> paintImage(slide, ppt, image, pictureCache);
                }
            }
        }
        for (int i = 0; i < slides.size(); i++) {
            String note = deck.notes().get(i);
            if (note != null && !note.isBlank()) {
                writeNotes(slides.get(i), note);
            }
        }
        return ppt;
    }

    /** 图片：解析 asset:* 引用 → 读资产字节 → POI 图片；缺失时跳过并记 debug（不阻断出片） */
    private void paintImage(XSLFSlide slide, XMLSlideShow ppt, ImageOp op,
                            Map<String, XSLFPictureData> pictureCache) {
        if (op.src() == null || !ThemeAssetService.isAssetRef(op.src())) {
            log.debug("非资产图片引用，跳过: {}", op.src());
            return;
        }
        byte[] bytes = themeAssetService.readBySrc(op.src());
        if (bytes == null) {
            log.debug("背景图资产缺失，跳过: {}", op.src());
            return;
        }
        try {
            XSLFPictureData pictureData = pictureCache.get(op.src());
            if (pictureData == null) {
                pictureData = ppt.addPicture(bytes, detectPictureType(bytes));
                pictureCache.put(op.src(), pictureData);
            }
            XSLFPictureShape picture = slide.createPicture(pictureData);
            picture.setAnchor(new Rectangle2D.Double(op.x(), op.y(), op.w(), op.h()));
            if (op.opacity() < 1.0) {
                applyPictureAlpha(picture, op.opacity());
            }
        } catch (Exception e) {
            log.warn("背景图绘制失败，跳过: {}", e.getMessage());
        }
    }

    private PictureData.PictureType detectPictureType(byte[] bytes) {
        boolean png = bytes.length > 8 && (bytes[0] & 0xFF) == 0x89 && bytes[1] == 'P' && bytes[2] == 'N' && bytes[3] == 'G';
        return png ? PictureData.PictureType.PNG : PictureData.PictureType.JPEG;
    }

    /** 图片透明度：a:blip 注入 alphaModFix；失败时按不透明绘制（不阻断出片） */
    private void applyPictureAlpha(XSLFPictureShape picture, double opacity) {
        try {
            int amount = (int) Math.round(Math.max(0.05, Math.min(1.0, opacity)) * 100000);
            org.openxmlformats.schemas.presentationml.x2006.main.CTPicture ct =
                    (org.openxmlformats.schemas.presentationml.x2006.main.CTPicture) picture.getXmlObject();
            ct.getBlipFill().getBlip().addNewAlphaModFix().setAmt(amount);
        } catch (Exception e) {
            log.warn("图片透明度注入失败，按不透明绘制: {}", e.getMessage());
        }
    }

    private void paintRect(XSLFSlide slide, RectOp op, ThemeToken theme) {
        XSLFAutoShape shape = slide.createAutoShape();
        shape.setShapeType(op.radius() > 0 ? ShapeType.ROUND_RECT : ShapeType.RECT);
        shape.setAnchor(new Rectangle2D.Double(op.x(), op.y(), op.w(), op.h()));
        if (op.gradient() != null) {
            if (!applyGradient(shape, op)) {
                // 渐变注入失败降级纯色（两色中点）
                shape.setFillColor(midColor(op.fill(), op.gradient().fillTo()));
            }
        } else if (op.fill() != null) {
            shape.setFillColor(Color.decode(op.fill()));
        } else {
            shape.setFillColor(null);
        }
        if (op.stroke() != null && op.strokeWidth() > 0) {
            shape.setLineColor(Color.decode(op.stroke()));
            shape.setLineWidth(op.strokeWidth());
        } else {
            shape.setLineColor(null);
        }
        if (op.radius() > 0) {
            applyCornerRadius(shape, op.radius(), op.w(), op.h());
        }
    }

    /** 圆角半径 → roundRect 的 adj 值（1/100000 相对单位，上限 50000） */
    private void applyCornerRadius(XSLFAutoShape shape, double radius, double w, double h) {
        try {
            CTShapeProperties spPr = ((CTShape) shape.getXmlObject()).getSpPr();
            CTPresetGeometry2D geom = spPr.getPrstGeom();
            CTGeomGuideList avLst = geom.isSetAvLst() ? geom.getAvLst() : geom.addNewAvLst();
            int adj = (int) Math.min(50000, Math.max(0, radius * 100000 / Math.min(w, h)));
            CTGeomGuide guide = avLst.addNewGd();
            guide.setName("adj");
            guide.setFmla("val " + adj);
        } catch (Exception e) {
            log.debug("圆角半径注入失败，按默认圆角: {}", e.getMessage());
        }
    }

    /** 两停靠点线性渐变注入 a:gradFill；失败返回 false 由调用方降级纯色 */
    private boolean applyGradient(XSLFAutoShape shape, RectOp op) {
        try {
            RectOp.Gradient gradient = op.gradient();
            CTShapeProperties spPr = ((CTShape) shape.getXmlObject()).getSpPr();
            CTGradientFillProperties grad = spPr.addNewGradFill();
            var stops = grad.addNewGsLst();
            CTGradientStop stop0 = stops.addNewGs();
            stop0.setPos(0);
            stop0.addNewSrgbClr().setVal(rgbBytes(op.fill()));
            CTGradientStop stop1 = stops.addNewGs();
            stop1.setPos(100000);
            stop1.addNewSrgbClr().setVal(rgbBytes(gradient.fillTo()));
            CTLinearShadeProperties lin = grad.addNewLin();
            double dx = gradient.x2() - gradient.x1();
            double dy = gradient.y2() - gradient.y1();
            double degrees = Math.toDegrees(Math.atan2(dy, dx));
            if (degrees < 0) {
                degrees += 360;
            }
            lin.setAng((int) Math.round(degrees * 60000));
            lin.setScaled(false);
            return true;
        } catch (Exception e) {
            log.warn("渐变背景注入失败，降级纯色: {}", e.getMessage());
            return false;
        }
    }

    private byte[] rgbBytes(String hex) {
        Color color = Color.decode(hex.startsWith("#") ? hex : "#" + hex);
        return new byte[]{(byte) color.getRed(), (byte) color.getGreen(), (byte) color.getBlue()};
    }

    private Color midColor(String a, String b) {
        try {
            Color ca = Color.decode(a);
            Color cb = Color.decode(b);
            return new Color((ca.getRed() + cb.getRed()) / 2,
                    (ca.getGreen() + cb.getGreen()) / 2,
                    (ca.getBlue() + cb.getBlue()) / 2);
        } catch (Exception e) {
            return new Color(0x6B, 0x62, 0xC0);
        }
    }

    private void paintText(XSLFSlide slide, TextOp op, ThemeToken theme) {
        XSLFTextBox box = slide.createTextBox();
        box.setAnchor(new Rectangle2D.Double(op.x(), op.y(), op.w(), op.h()));
        box.setLeftInset(0d);
        box.setRightInset(0d);
        box.setTopInset(0d);
        box.setBottomInset(0d);
        box.setTextAutofit(TextShape.TextAutofit.NONE);
        box.setWordWrap(op.wrap());
        box.setVerticalAlignment(switch (op.valign()) {
            case MIDDLE -> VerticalAlignment.MIDDLE;
            case BOTTOM -> VerticalAlignment.BOTTOM;
            default -> VerticalAlignment.TOP;
        });
        String fontFamily = switch (op.fontRole()) {
            case HEADING -> theme.font("heading");
            case MONO -> theme.font("mono");
            default -> theme.font("body");
        };
        List<List<TextRun>> paragraphs = splitParagraphs(op.runs());
        List<XSLFTextParagraph> target = box.getTextParagraphs();
        for (int i = 0; i < paragraphs.size(); i++) {
            XSLFTextParagraph paragraph = i == 0 && !target.isEmpty()
                    ? target.get(0) : box.addNewTextParagraph();
            paragraph.setTextAlign(switch (op.align()) {
                case CENTER -> org.apache.poi.sl.usermodel.TextParagraph.TextAlign.CENTER;
                case RIGHT -> org.apache.poi.sl.usermodel.TextParagraph.TextAlign.RIGHT;
                default -> org.apache.poi.sl.usermodel.TextParagraph.TextAlign.LEFT;
            });
            paragraph.setLineSpacing(100 * op.lineHeight());
            paragraph.setSpaceBefore(0d);
            paragraph.setSpaceAfter(0d);
            for (TextRun run : paragraphs.get(i)) {
                if (run.text() == null || run.text().isEmpty()) {
                    continue;
                }
                XSLFTextRun poiRun = paragraph.addNewTextRun();
                poiRun.setText(run.text());
                poiRun.setFontSize(op.size());
                poiRun.setBold(run.isBold(op.bold()));
                poiRun.setItalic(run.isItalic());
                poiRun.setFontColor(Color.decode(run.colorOr(op.color())));
                poiRun.setFontFamily(run.isMono() ? theme.font("mono") : fontFamily);
            }
        }
    }

    /** runs 按 \n 拆段（折行结果以 \n 连接行） */
    private List<List<TextRun>> splitParagraphs(List<TextRun> runs) {
        List<List<TextRun>> paragraphs = new ArrayList<>();
        List<TextRun> current = new ArrayList<>();
        for (TextRun run : runs) {
            String text = run.text() == null ? "" : run.text();
            String[] parts = text.split("\n", -1);
            for (int i = 0; i < parts.length; i++) {
                if (i > 0) {
                    paragraphs.add(current);
                    current = new ArrayList<>();
                }
                if (!parts[i].isEmpty()) {
                    current.add(new TextRun(parts[i], run.bold(), run.italic(), run.color(), run.mono()));
                }
            }
        }
        paragraphs.add(current);
        if (paragraphs.isEmpty()) {
            paragraphs.add(new ArrayList<>());
        }
        return paragraphs;
    }

    /** 备注：找 BODY placeholder 写入；取不到跳过记 debug，不阻断 */
    private void writeNotes(XSLFSlide slide, String note) {
        try {
            XSLFNotes notes = slide.getNotes();
            if (notes == null) {
                log.debug("notes 页不可用，跳过备注");
                return;
            }
            for (XSLFTextShape placeholder : notes.getPlaceholders()) {
                if (placeholder.getTextType() == Placeholder.BODY) {
                    placeholder.setText(note);
                    return;
                }
            }
            log.debug("notes 页无 BODY placeholder，跳过备注");
        } catch (Exception e) {
            log.debug("备注写入失败，跳过: {}", e.getMessage());
        }
    }
}