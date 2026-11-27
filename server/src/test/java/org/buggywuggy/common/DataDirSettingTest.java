/*
 * BuggyWuggy — open source, self-hosted issue tracker
 * Copyright (C) 2026 The BuggyWuggy contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package org.buggywuggy.common;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;

/** {@code buggywuggy.data-dir} is a file system path, also when it starts with {@code ../} (in a servlet context, as the server runs). */
class DataDirSettingTest {

    static class Uses {
        final Path dataDir;

        Uses(@Value("${buggywuggy.data-dir}") Path dataDir) {
            this.dataDir = dataDir;
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"../data", "data", "./data", "../../srv/buggywuggy", "/var/lib/buggywuggy"})
    void readsTheSettingAsAFilePath(String setting) {
        new WebApplicationContextRunner()
                .withUserConfiguration(CommonConfiguration.class)
                .withBean(Uses.class)
                .withPropertyValues("buggywuggy.data-dir=" + setting)
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    assertThat(context.getBean(Uses.class).dataDir).isEqualTo(Path.of(setting));
                });
    }
}
