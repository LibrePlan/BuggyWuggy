/*
 * BuggyWuggy — open source, self-hosted issue tracker
 * Copyright (C) 2026 The BuggyWuggy contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package org.buggywuggy.report;

import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.imageio.ImageIO;
import org.buggywuggy.attachment.AttachmentDtos.AttachmentResponse;
import org.buggywuggy.attachment.AttachmentService;
import org.springframework.stereotype.Component;

/**
 * Images in the Markdown of an issue, from its own attachments only, as on the screen:
 * {@code attachment:shot.png} or {@code /api/v1/attachments/12/content}. Large images are made
 * smaller; other formats than PNG and JPEG become PNG.
 */
@Component
public class IssueImages {

    /** Larger attachments are not read: shown as their link. */
    static final long MAX_BYTES = 10L * 1024 * 1024;
    /** Images are made at most this wide (pixels), which is enough for print at A4 width. */
    static final int MAX_WIDTH = 1600;
    /** At most this many images per report. */
    static final int MAX_IMAGES = 50;

    private static final String ATTACHMENT = "attachment:";
    private static final Pattern OWN_CONTENT = Pattern.compile("^/api/v1/attachments/(\\d+)/content$");

    private final AttachmentService attachments;

    public IssueImages(AttachmentService attachments) {
        this.attachments = attachments;
    }

    /** Markdown for the texts of one issue: images from its attachments. */
    public MarkdownToReport markdown(ReportContext c, String issueKey) {
        List<AttachmentResponse> list = attachments.list(c.user(), issueKey);
        Map<String, Optional<ReportDocument.Image>> cache = new HashMap<>();
        int[] count = {0};
        return new MarkdownToReport(c.baseUrl(), src -> cache.computeIfAbsent(src, s -> {
            Optional<AttachmentResponse> found = find(list, s);
            if (found.isEmpty() || found.get().size() > MAX_BYTES || count[0] >= MAX_IMAGES
                    || !found.get().mediaType().startsWith("image/")) {
                return Optional.empty();
            }
            count[0]++;
            try (InputStream in = attachments.download(c.user(), found.get().id()).content().getInputStream()) {
                return image(in.readAllBytes(), found.get().fileName());
            } catch (IOException | RuntimeException e) {
                return Optional.empty();
            }
        }));
    }

    /** The newest attachment with that name, or with that id in its content address. */
    static Optional<AttachmentResponse> find(List<AttachmentResponse> list, String src) {
        if (src == null) {
            return Optional.empty();
        }
        Matcher own = OWN_CONTENT.matcher(src);
        if (own.matches()) {
            long id = Long.parseLong(own.group(1));
            return list.stream().filter(a -> a.id() == id).findFirst();
        }
        if (!src.toLowerCase(Locale.ROOT).startsWith(ATTACHMENT)) {
            return Optional.empty();
        }
        String name = src.substring(ATTACHMENT.length());
        try {
            name = URLDecoder.decode(name.replace("+", "%2B"), StandardCharsets.UTF_8);
        } catch (IllegalArgumentException e) {
            // keep it as written
        }
        String wanted = name.strip().toLowerCase(Locale.ROOT);
        AttachmentResponse newest = null;
        for (AttachmentResponse a : list) {
            if (a.fileName().toLowerCase(Locale.ROOT).equals(wanted)) {
                newest = a;
            }
        }
        return Optional.ofNullable(newest);
    }

    /** PNG or JPEG of at most {@link #MAX_WIDTH} pixels wide, or empty when it is not an image. */
    static Optional<ReportDocument.Image> image(byte[] data, String alt) throws IOException {
        Optional<String> type = ReportBranding.typeOf(data);
        BufferedImage image = ImageIO.read(new ByteArrayInputStream(data));
        if (image == null) {
            return Optional.empty();
        }
        if (type.isPresent() && image.getWidth() <= MAX_WIDTH) {
            return Optional.of(new ReportDocument.Image(data, type.get(), image.getWidth(), image.getHeight(), alt));
        }
        int width = Math.min(MAX_WIDTH, image.getWidth());
        int height = Math.max(1, image.getHeight() * width / image.getWidth());
        BufferedImage scaled = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = scaled.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.drawImage(image, 0, 0, width, height, null);
        g.dispose();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(scaled, "png", out);
        return Optional.of(new ReportDocument.Image(out.toByteArray(), "image/png", width, height, alt));
    }
}
