/*
 * BuggyWuggy — open source, self-hosted issue tracker
 * Copyright (C) 2026 The BuggyWuggy contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package org.buggywuggy.license;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import org.junit.jupiter.api.Test;

class LicenseCodeTest {

    private final LicenseCode codes = new LicenseCode(LicenseKeys.PUBLIC);

    @Test
    void acceptsOnlyCodesSignedForTheChallenge() {
        String challenge = codes.newChallenge();
        assertThat(challenge).matches("BW(-[0-9A-HJKMNP-TV-Z]{4}){4}");
        LocalDate until = LocalDate.of(2027, 11, 13);
        String code = LicenseKeys.sign(challenge, until);

        assertThat(codes.verify(challenge, code)).contains(until);
        assertThat(codes.verify(challenge.toLowerCase(), " " + code + "\n")).contains(until);
        assertThat(codes.verify(codes.newChallenge(), code)).isEmpty();
        assertThat(codes.verify(challenge, code.substring(0, code.length() - 2) + "AA")).isEmpty();
        assertThat(codes.verify(challenge, "BWL1-nonsense")).isEmpty();
        assertThat(codes.verify(challenge, null)).isEmpty();
        // Signed with another key, such as the one in the source code.
        assertThat(new LicenseCode().verify(challenge, code)).isEmpty();
    }

    @Test
    void aV2CodeIsSignedForTheReferenceOfTheChallenge() {
        String challenge = codes.newChallenge();
        String reference = LicenseCode.reference(challenge);
        assertThat(reference).matches(LicenseCode.REFERENCE).isEqualTo(LicenseCode.reference(challenge.toLowerCase()));
        assertThat(LicenseCode.reference(codes.newChallenge())).isNotEqualTo(reference);
        LocalDate until = LocalDate.of(2027, 12, 5);
        String code = LicenseKeys.signV2(reference, until);
        assertThat(code).startsWith("BWL2-");

        assertThat(codes.verify(challenge, code)).contains(until);
        // Only the installation with the challenge: the reference itself is not enough.
        assertThat(codes.verify(reference, code)).isEmpty();
        assertThat(codes.verify(codes.newChallenge(), code)).isEmpty();
        // A v1 signature does not pass as v2, nor the other way round.
        assertThat(codes.verify(challenge, "BWL2-" + LicenseKeys.sign(challenge, until).substring(5))).isEmpty();
    }

    @Test
    void theReferenceIsStable() {
        // Fixed: donation-desk computes the same reference (internal/tools/license, test vector).
        assertThat(LicenseCode.reference("BW-0000-0000-0000-0000")).isEqualTo(LicenseCode.reference("bw-0000-0000-0000-0000 "));
        assertThat(LicenseCode.reference("BW-0000-0000-0000-0000")).isEqualTo("D-G83Q-H2WF-8Z6P-V5MY");
    }

    @Test
    void aV2CodeOfTheLicenseToolIsAccepted() {
        // The vector of internal/tools/license (tests/test_license.py), with its throwaway key.
        LicenseCode codes = new LicenseCode("MCowBQYDK2VwAyEAexS3wnqv3rOugGPZ2XjnRaIx4CkbXMx/oJircYGyjZ0=");
        String code = "BWL2-AABSvz8ESTYj3SOtaxcUKBOxD42m7-9nCBngKfzAVBuJIBt2idBviPh6qBL6qXo3h_D45j0RQ5poK4yg-mHVp8ITDAo";
        assertThat(LicenseCode.reference("BW-7K2D-QX9M-4RTA-P0ZC")).isEqualTo("D-1XR6-JEZ4-N47Z-RM1V");
        assertThat(codes.verify("BW-7K2D-QX9M-4RTA-P0ZC", code)).contains(LocalDate.of(2027, 12, 31));
        assertThat(codes.verify("BW-0000-0000-0000-0000", code)).isEmpty();
    }
}
