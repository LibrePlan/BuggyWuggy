/*
 * BuggyWuggy — open source, self-hosted issue tracker
 * Copyright (C) 2026 The BuggyWuggy contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package org.buggywuggy.support;

import static org.buggywuggy.common.ApiException.forbidden;

import jakarta.mail.internet.AddressException;
import jakarta.mail.internet.InternetAddress;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.buggywuggy.common.ApiNullable;
import org.buggywuggy.common.BuildVersionController;
import org.buggywuggy.common.BuildVersionController.BuildVersionResponse;
import org.buggywuggy.demo.DemoMode;
import org.buggywuggy.mail.HtmlMail;
import org.buggywuggy.mail.IssueMarkdown;
import org.buggywuggy.mail.MailOutbox;
import org.buggywuggy.mail.MailTransport;
import org.buggywuggy.security.BuggyWuggyPrincipal;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.util.HtmlUtils;

/**
 * Requests for paid services and training (Help → Support and training), offered by Coderial BV
 * and mailed to {@code buggywuggy.support.address}. Apart from donations: available to every
 * user, whether or not the installation donates, and the mail says nothing about donations.
 * Reply-To is the user's own address, so that an answer reaches them.
 */
@Service
@Transactional
public class SupportService {

    private static final Logger log = LoggerFactory.getLogger(SupportService.class);

    public enum SupportType {
        SERVICE("Service request"),
        TRAINING("Training request");

        private final String label;

        SupportType(String label) {
            this.label = label;
        }

        public String label() {
            return label;
        }
    }

    /**
     * {@code allowed}: false only for the shared demo account. {@code to}: where requests go;
     * {@code mailConfigured}: whether BuggyWuggy sends the mail itself, or shows it to send by hand.
     */
    public record SupportStatus(boolean allowed, boolean demoAccount, boolean mailConfigured, String to) {
    }

    public record SupportRequest(
            @NotNull SupportType type,
            @NotBlank @Size(max = 200) String subject,
            @NotBlank @Size(max = 20_000) String message,
            @ApiNullable @Size(max = 200) String organisation,
            @ApiNullable @Size(max = 50) String phone) {
    }

    /** The mail as it was queued, so it can also be sent by hand when BuggyWuggy cannot send mail. */
    public record SupportResponse(boolean mailConfigured, String to, String subject, String text) {
    }

    private final NamedParameterJdbcTemplate jdbc;
    private final MailOutbox outbox;
    private final MailTransport transport;
    private final BuildVersionController version;
    private final DemoMode demo;
    private final String baseUrl;
    private final String to;

    public SupportService(NamedParameterJdbcTemplate jdbc, MailOutbox outbox, MailTransport transport,
            BuildVersionController version, DemoMode demo, @Value("${buggywuggy.base-url}") String baseUrl,
            @Value("${buggywuggy.support.address:sales@coderial.com}") String to) {
        this.jdbc = jdbc;
        this.outbox = outbox;
        this.transport = transport;
        this.version = version;
        this.demo = demo;
        this.baseUrl = baseUrl;
        this.to = to.strip();
    }

    @Transactional(readOnly = true)
    public SupportStatus status(BuggyWuggyPrincipal user) {
        boolean demoAccount = demo.isDemoUser(user);
        return new SupportStatus(!demoAccount, demoAccount, transport.configured(), to);
    }

    /** Queues the request mail; 403 for the shared demo account. */
    public SupportResponse send(BuggyWuggyPrincipal user, SupportRequest request) {
        if (demo.isDemoUser(user)) {
            throw forbidden("support.demo-account");
        }
        String email = jdbc.queryForObject("select email from user_account where id = :id", Map.of("id", user.id()),
                String.class);
        Optional<String> replyTo = address(email);
        BuildVersionResponse build = version.version();
        String buildVersion = build.version() + (build.commit() == null ? "" : " (" + build.commit() + ")");
        String summary = request.subject().strip().replaceAll("\\s+", " ");
        String subject = "BuggyWuggy " + request.type().label().toLowerCase(Locale.ROOT) + ": " + summary;

        Map<String, String> fields = new LinkedHashMap<>();
        fields.put("Type", request.type().label());
        fields.put("Subject", summary);
        fields.put("From", user.displayName() + " (" + user.getUsername() + ")"
                + replyTo.map(a -> " <" + a + ">").orElse(", no e-mail address"));
        fields.put("Organisation", blank(request.organisation()).orElse("–"));
        fields.put("Phone", blank(request.phone()).orElse("–"));
        fields.put("Installation", baseUrl);
        fields.put("Version", buildVersion);

        String message = request.message().strip();
        String intro = "A request for " + (request.type() == SupportType.TRAINING ? "training" : "services")
                + " from a BuggyWuggy installation.";
        StringBuilder text = new StringBuilder(intro).append("\n\n");
        StringBuilder html = new StringBuilder("<p>").append(HtmlUtils.htmlEscape(intro))
                .append("</p><table style=\"border-collapse: collapse; margin-bottom: 16px;\">");
        fields.forEach((label, value) -> {
            text.append(label).append(": ").append(value).append('\n');
            html.append("<tr><td style=\"padding: 2px 12px 2px 0; vertical-align: top;\"><b>")
                    .append(HtmlUtils.htmlEscape(label)).append("</b></td><td style=\"padding: 2px 0;\">")
                    .append(HtmlUtils.htmlEscape(value)).append("</td></tr>");
        });
        html.append("</table>");
        text.append('\n').append(message).append('\n');
        html.append("<div>").append(IssueMarkdown.toHtml(message, new IssueMarkdown.Links(baseUrl, baseUrl, Set.of())))
                .append("</div>");

        Map<String, String> headers = new LinkedHashMap<>();
        // Written by a person: an answer is welcome.
        headers.put("Auto-Submitted", "no");
        headers.put("X-BuggyWuggy-Support", request.type().name().toLowerCase(Locale.ROOT));
        headers.put("X-BuggyWuggy-Version", buildVersion);
        headers.put("X-BuggyWuggy-Installation", baseUrl);
        outbox.enqueue(null, to, replyTo.orElse(null), headers, subject, HtmlMail.document(html.toString()),
                text.toString());
        log.info("Support request ({}) by {} queued for {}", request.type().label(), user.getUsername(), to);
        return new SupportResponse(transport.configured(), to, subject, text.toString());
    }

    private static Optional<String> blank(String value) {
        return value == null || value.isBlank() ? Optional.empty() : Optional.of(value.strip());
    }

    /** A valid address for Reply-To, if the user has one. */
    private static Optional<String> address(String email) {
        if (email == null || email.isBlank()) {
            return Optional.empty();
        }
        try {
            return Optional.of(new InternetAddress(email.strip(), true).getAddress());
        } catch (AddressException e) {
            return Optional.empty();
        }
    }
}
