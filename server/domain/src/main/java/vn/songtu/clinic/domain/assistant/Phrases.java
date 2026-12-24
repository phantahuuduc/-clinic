package vn.songtu.clinic.domain.assistant;

import java.text.Normalizer;
import java.util.Collection;
import java.util.Locale;
import java.util.regex.Pattern;
import vn.songtu.clinic.domain.shared.Text;

/**
 * Tìm cụm từ tiếng Việt trong câu người dùng gõ. Câu có dấu thì so đúng dấu, vì bỏ dấu là “từ từ” thành “tự tử”;
 * câu gõ không dấu thì đành so không dấu.
 */
final class Phrases {

    private final String text;
    private final boolean plain;

    Phrases(String raw) {
        String s = Normalizer.normalize(raw == null ? "" : raw, Normalizer.Form.NFC).toLowerCase(Locale.ROOT).replaceAll("\\s+", " ").strip();
        this.text = s;
        this.plain = s.equals(Text.searchable(s));
    }

    boolean has(String phrase) { return find(phrase).find(); }

    /** Chỉ dùng cho cụm từ mà bỏ dấu đi sẽ thành từ khác. */
    boolean hasExactly(String phrase) { return !plain && has(phrase); }

    boolean any(Collection<String> phrases) { return phrases.stream().anyMatch(this::has); }

    boolean any(String... phrases) { return any(java.util.List.of(phrases)); }

    private java.util.regex.Matcher find(String phrase) {
        return Pattern.compile("(?<![\\p{L}\\d])" + Pattern.quote(plain ? Text.searchable(phrase) : phrase) + "(?![\\p{L}\\d])").matcher(text);
    }

    String text() { return text; }
}
