package org.buggywuggy.language;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.buggywuggy.mail.MailTemplateKey;
import org.junit.jupiter.api.Test;

/**
 * Every shipped translation of the server texts is complete (docs/plan-i18n.md, section 5):
 * the same message keys as English with the same placeholders, and every built-in mail template
 * and process template with the same keywords. The web's texts are checked by
 * web/src/locales/locales.test.ts.
 */
class TranslationsTest {

    private static final Path RESOURCES = Path.of("src/main/resources");
    private static final Pattern MESSAGE_ARGUMENT = Pattern.compile("\\{(\\d+|min|max)[^}]*}");
    private static final Pattern KEYWORD = Pattern.compile("\\{\\{\\s*([a-z][a-z0-9._-]*)\\s*}}");

    private static List<String> languages() throws IOException {
        List<String> result = new ArrayList<>();
        try (Stream<Path> files = Files.list(RESOURCES.resolve("i18n"))) {
            files.map(f -> f.getFileName().toString())
                    .filter(n -> n.startsWith("messages_") && n.endsWith(".properties"))
                    .map(n -> n.substring("messages_".length(), n.length() - ".properties".length()))
                    .sorted().forEach(result::add);
        }
        return result;
    }

    private static Map<String, String> messages(String file) throws IOException {
        Properties properties = new Properties();
        try (InputStream in = Files.newInputStream(RESOURCES.resolve("i18n").resolve(file))) {
            properties.load(new InputStreamReader(in, StandardCharsets.UTF_8));
        }
        Map<String, String> result = new TreeMap<>();
        properties.forEach((k, v) -> result.put((String) k, (String) v));
        return result;
    }

    /** Placeholders, without MessageFormat's quoted text ('…'), which is printed literally. */
    private static Set<String> arguments(String message) {
        Set<String> result = new TreeSet<>();
        Matcher m = MESSAGE_ARGUMENT.matcher(message.replaceAll("'[^']*'", ""));
        while (m.find()) {
            result.add(m.group(1));
        }
        return result;
    }

    private static Set<String> keywords(String text) {
        Set<String> result = new TreeSet<>();
        Matcher m = KEYWORD.matcher(text);
        while (m.find()) {
            result.add(m.group(1));
        }
        return result;
    }

    @Test
    void thereIsAtLeastTheDutchTranslation() throws IOException {
        assertThat(languages()).contains("nl");
    }

    @Test
    void everyMailTemplateHasANameAndDescription() throws IOException {
        // Administration → E-mail shows them; a missing one shows its key.
        Map<String, String> english = messages("messages.properties");
        for (MailTemplateKey key : MailTemplateKey.values()) {
            assertThat(english).as(key.key()).containsKeys(
                    "mail.template." + key.key() + ".name", "mail.template." + key.key() + ".description");
        }
    }

    @Test
    void everyTranslationHasEveryMessageWithTheSamePlaceholders() throws IOException {
        Map<String, String> english = messages("messages.properties");
        for (String language : languages()) {
            Map<String, String> translated = messages("messages_" + language + ".properties");
            assertThat(translated.keySet()).as("keys of messages_%s.properties", language)
                    .containsExactlyInAnyOrderElementsOf(english.keySet());
            for (var e : english.entrySet()) {
                assertThat(arguments(translated.get(e.getKey())))
                        .as("placeholders of %s in messages_%s.properties", e.getKey(), language)
                        .isEqualTo(arguments(e.getValue()));
            }
        }
    }

    @Test
    void everyTranslationHasEveryMailTemplateWithTheSameKeywords() throws IOException {
        assertSameFiles("mail-templates");
    }

    @Test
    void everyTranslationHasEveryProcessTemplate() throws IOException {
        assertSameFiles("process-templates");
    }

    private static void assertSameFiles(String directory) throws IOException {
        Path english = RESOURCES.resolve(directory).resolve("en");
        Set<String> names = names(english);
        for (String language : languages()) {
            Path translated = RESOURCES.resolve(directory).resolve(language);
            assertThat(names(translated)).as("%s/%s", directory, language).isEqualTo(names);
            for (String name : names) {
                assertThat(keywords(Files.readString(translated.resolve(name))))
                        .as("keywords of %s/%s/%s", directory, language, name)
                        .isEqualTo(keywords(Files.readString(english.resolve(name))));
            }
        }
    }

    private static Set<String> names(Path directory) throws IOException {
        if (!Files.isDirectory(directory)) {
            return Set.of();
        }
        try (Stream<Path> files = Files.list(directory)) {
            return files.map(f -> f.getFileName().toString()).collect(TreeSet::new, Set::add, Set::addAll);
        }
    }

    /** The texts of an example-data file; everything else must be the same in every language. */
    private static final Set<String> EXAMPLE_TEXTS = Set.of("name", "description", "summary", "text", "subject",
            "action", "expected", "note", "reason", "column");

    /** The example projects (docs/plan-example-data.md): every translation tells the same story. */
    @Test
    void exampleDataHasTheSameStructureInEveryLanguage() throws IOException {
        Path root = RESOURCES.resolve("example-data");
        var yaml = tools.jackson.dataformat.yaml.YAMLMapper.builder().build();
        var english = skeleton(yaml.readTree(root.resolve("en/examples.yaml").toFile()));
        List<Path> files;
        try (Stream<Path> dirs = Files.list(root)) {
            files = dirs.map(d -> d.resolve("examples.yaml")).filter(Files::exists).toList();
        }
        assertThat(files).hasSizeGreaterThan(1);
        for (Path file : files) {
            assertThat(skeleton(yaml.readTree(file.toFile()))).as(file.toString()).isEqualTo(english);
        }
    }

    private static Object skeleton(tools.jackson.databind.JsonNode node) {
        if (node.isObject()) {
            Map<String, Object> map = new TreeMap<>();
            for (var field : node.properties()) {
                map.put(field.getKey(), EXAMPLE_TEXTS.contains(field.getKey()) && field.getValue().isString()
                        ? "<text>" : skeleton(field.getValue()));
            }
            return map;
        }
        if (node.isArray()) {
            List<Object> list = new ArrayList<>();
            node.forEach(n -> list.add(skeleton(n)));
            return list;
        }
        return node.asString();
    }
}
