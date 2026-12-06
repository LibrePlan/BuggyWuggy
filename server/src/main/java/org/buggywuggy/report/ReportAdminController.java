/*
 * BuggyWuggy — open source, self-hosted issue tracker
 * Copyright (C) 2026 The BuggyWuggy contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package org.buggywuggy.report;

import static org.buggywuggy.report.ReportDocument.cell;
import static org.buggywuggy.report.ReportDocument.widths;

import jakarta.validation.Valid;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.List;
import org.buggywuggy.common.ApiException;
import org.buggywuggy.report.ReportBranding.BrandingResponse;
import org.buggywuggy.report.ReportBranding.UpdateBrandingRequest;
import org.buggywuggy.report.ReportDocument.Box;
import org.buggywuggy.report.ReportDocument.Text;
import org.buggywuggy.report.ReportRenderer.ReportFormat;
import org.buggywuggy.security.BuggyWuggyPrincipal;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/** Administration → Reports: organisation, logo, paper, and a sample (docs/plan-reports.md). */
@RestController
@RequestMapping("/api/v1/admin/reports")
public class ReportAdminController {

    private final ReportBranding branding;
    private final ReportRenderer renderer;

    public ReportAdminController(ReportBranding branding, ReportRenderer renderer) {
        this.branding = branding;
        this.renderer = renderer;
    }

    @GetMapping
    public BrandingResponse get() {
        return branding.get();
    }

    @PutMapping
    public BrandingResponse update(@AuthenticationPrincipal BuggyWuggyPrincipal user,
            @Valid @RequestBody UpdateBrandingRequest request) {
        return branding.update(user, request);
    }

    @PostMapping(path = "/logo", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public BrandingResponse setLogo(@AuthenticationPrincipal BuggyWuggyPrincipal user,
            @RequestPart("file") MultipartFile file) {
        if (file.getSize() > ReportBranding.MAX_LOGO_BYTES) {
            throw ApiException.badRequest("report.logo-too-large", ReportBranding.MAX_LOGO_BYTES / 1024);
        }
        try {
            return branding.setLogo(user, file.getBytes());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @DeleteMapping("/logo")
    public BrandingResponse removeLogo(@AuthenticationPrincipal BuggyWuggyPrincipal user) {
        return branding.removeLogo(user);
    }

    /** Back to the BuggyWuggy logo that a new installation has. */
    @PostMapping("/logo/default")
    public BrandingResponse defaultLogo(@AuthenticationPrincipal BuggyWuggyPrincipal user) {
        return branding.defaultLogo(user);
    }

    @GetMapping("/logo")
    public ResponseEntity<byte[]> logo() {
        ReportDocument.Image logo = branding.branding().logo();
        if (logo == null) {
            throw ApiException.notFound("report.logo-none");
        }
        return ResponseEntity.ok().contentType(MediaType.parseMediaType(logo.mediaType()))
                .header("Cache-Control", "no-store").body(logo.data());
    }

    /** One page with the header and footer, a table with check boxes and some Markdown. */
    @GetMapping("/sample")
    public ResponseEntity<byte[]> sample(@AuthenticationPrincipal BuggyWuggyPrincipal user,
            @RequestParam ReportFormat format, @RequestParam(defaultValue = "false") boolean pdfa) {
        ReportContext context = renderer.context(user);
        ReportDocument document = new ReportDocument(context.t("report.sample.title"))
                .fileName("sample-" + context.today())
                .scope(context.t("report.sample.scope"));
        document.heading(2, context.t("report.sample.heading"));
        document.addAll(MarkdownToReport.plain().blocks(context.t("report.sample.text")));
        document.add(ReportDocument.table(widths(1, 6, 2), List.of("#", context.t("report.sample.step"),
                context.t("report.result")), List.of(
                        List.of(cell("1"), cell(context.t("report.sample.step1")),
                                cell(new Box(true), Text.plain(context.t("report.passed")))),
                        List.of(cell("2"), cell(context.t("report.sample.step2")),
                                cell(new Box(false), Text.plain(context.t("report.passed") + "  "), new Box(false),
                                        Text.plain(context.t("report.failed"))))), 10));
        return renderer.response(document, context, context.t("report.sample.context"), format, pdfa);
    }
}
