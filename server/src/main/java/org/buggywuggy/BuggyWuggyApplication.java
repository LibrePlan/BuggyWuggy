/*
 * BuggyWuggy — open source, self-hosted issue tracker
 * Copyright (C) 2026 The BuggyWuggy contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU Affero General Public License as published
 * by the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU Affero General Public License for more details.
 *
 * You should have received a copy of the GNU Affero General Public License
 * along with this program. If not, see <https://www.gnu.org/licenses/>.
 */
package org.buggywuggy;

import java.util.Arrays;
import org.buggywuggy.common.ConfigTemplate;
import org.buggywuggy.common.SecretsCommand;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class BuggyWuggyApplication {

    public static void main(String[] args) {
        if (Arrays.asList(args).contains(ConfigTemplate.COMMAND)) {
            // Print the configuration file template without starting the application.
            System.out.print(ConfigTemplate.text());
            return;
        }
        if (args.length > 0 && args[0].equals(SecretsCommand.COMMAND)) {
            // Make or export the keys for secrets without starting the application.
            System.exit(new SecretsCommand(System::getenv, System.out, System.err)
                    .run(Arrays.asList(args).subList(1, args.length)));
        }
        SpringApplication.run(BuggyWuggyApplication.class, args);
    }
}
