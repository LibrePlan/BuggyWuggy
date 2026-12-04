/*
 * BuggyWuggy — open source, self-hosted issue tracker
 * Copyright (C) 2026 The BuggyWuggy contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package org.buggywuggy.common;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class FileVariablesTest {

    @TempDir
    Path dir;

    @Test
    void readsTheFileOfEveryBuggyWuggyFileVariable() throws Exception {
        Path password = Files.writeString(dir.resolve("db-password"), "s3cr3t\n");
        Path token = Files.writeString(dir.resolve("token"), "two\nlines\r\n");
        Map<String, Object> values = FileVariables.read(Map.of(
                "BUGGYWUGGY_DB_PASSWORD_FILE", password.toString(),
                "BUGGYWUGGY_SETUP_TOKEN_FILE", " " + token + " ",
                "BUGGYWUGGY_FILE", "/nope",
                "OTHER_PASSWORD_FILE", "/nope",
                "BUGGYWUGGY_EMPTY_FILE", "",
                // Key files may hold raw bytes: SecretKeys reads them.
                "BUGGYWUGGY_TWO_FACTOR_KEY_FILE", "/nope"));
        assertThat(values).containsExactlyInAnyOrderEntriesOf(Map.of(
                "BUGGYWUGGY_DB_PASSWORD", "s3cr3t",
                "BUGGYWUGGY_SETUP_TOKEN", "two\nlines"));
    }

    @Test
    void anUnreadableFileStopsStartUp() {
        assertThatThrownBy(() -> FileVariables.read(Map.of("BUGGYWUGGY_MAIL_PASSWORD_FILE", dir.resolve("x").toString())))
                .hasMessageContaining("BUGGYWUGGY_MAIL_PASSWORD_FILE");
    }
}
