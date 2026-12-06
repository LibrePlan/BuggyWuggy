/*
 * BuggyWuggy — open source, self-hosted issue tracker
 * Copyright (C) 2026 The BuggyWuggy contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package org.buggywuggy.support;

import static org.assertj.core.api.Assertions.assertThat;

import com.icegreen.greenmail.junit5.GreenMailExtension;
import com.icegreen.greenmail.util.GreenMailUtil;
import com.icegreen.greenmail.util.ServerSetupTest;
import jakarta.mail.Message;
import jakarta.mail.internet.MimeMessage;
import org.buggywuggy.ApiClient;
import org.buggywuggy.IntegrationTest;
import org.buggywuggy.mail.MailOutbox;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.springframework.beans.factory.annotation.Autowired;

/** Help → Support and training: for every user, without a donation, mailed to Coderial. */
class SupportIntegrationTest extends IntegrationTest {

    @RegisterExtension
    static final GreenMailExtension smtp = new GreenMailExtension(ServerSetupTest.SMTP);

    @Autowired
    private MailOutbox outbox;

    @BeforeEach
    void clean() {
        jdbc.update("delete from license");
        jdbc.update("delete from license_request");
        jdbc.update("delete from mail_message");
    }

    @Test
    void everyUserCanAskForServicesAndTrainingWithoutADonation() throws Exception {
        ApiClient admin = setupAndLoginAdmin();
        createUser(admin, "otto", "otto-password-12");
        ApiClient otto = loginAs("otto", "otto-password-12");

        // No donation at all, and still allowed.
        var status = otto.get("/api/v1/support");
        assertThat(status.status()).as(status.toString()).isEqualTo(200);
        assertThat((Boolean) status.json("$.allowed")).isTrue();
        assertThat((String) status.json("$.to")).isEqualTo("sales@coderial.com");

        assertThat(otto.post("/api/v1/support", """
                {"type": "COMPLIMENT", "subject": "x", "message": "y"}""").status()).isEqualTo(400);
        var sent = otto.post("/api/v1/support", """
                {"type": "TRAINING", "subject": "Board training", "message": "For **12** people.",
                 "organisation": "Acme BV", "phone": "+31 20 123 4567"}""");
        assertThat(sent.status()).as(sent.toString()).isEqualTo(200);
        assertThat((String) sent.json("$.subject")).isEqualTo("BuggyWuggy training request: Board training");
        assertThat((String) sent.json("$.text")).contains("Organisation: Acme BV", "Phone: +31 20 123 4567",
                "otto (otto) <otto@example.org>", "For **12** people.").doesNotContain("onation");
        assertThat(otto.post("/api/v1/support", """
                {"type": "SERVICE", "subject": "Move to a new server", "message": "Can you help us?"}""").status())
                .isEqualTo(200);

        outbox.sendPending();
        MimeMessage[] mails = smtp.getReceivedMessages();
        assertThat(mails).hasSize(2).allSatisfy(m -> {
            assertThat(GreenMailUtil.getAddressList(m.getRecipients(Message.RecipientType.TO)))
                    .isEqualTo("sales@coderial.com");
            assertThat(GreenMailUtil.getAddressList(m.getReplyTo())).isEqualTo("otto@example.org");
            assertThat(m.getHeader("Auto-Submitted", null)).isEqualTo("no");
            // Nothing about donations: services are apart from them.
            assertThat(m.getHeader("X-BuggyWuggy-Donor-Code", null)).isNull();
        });
        assertThat(mails).extracting(m -> m.getHeader("X-BuggyWuggy-Support", null))
                .containsExactlyInAnyOrder("service", "training");

        assertThat(client().get("/api/v1/support").status()).isIn(401, 403);
    }
}
