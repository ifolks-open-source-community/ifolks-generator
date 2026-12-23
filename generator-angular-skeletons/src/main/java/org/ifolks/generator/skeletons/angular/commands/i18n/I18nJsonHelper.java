package org.ifolks.generator.skeletons.angular.commands.i18n;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Lightweight RFC-8259 compliant helper for reading and writing flat i18n JSON dictionaries
 * without introducing additional runtime dependencies into the generator modules.
 */
public final class I18nJsonHelper {

	private I18nJsonHelper() {
	}

	public static String escapeJson(String value) {
		if (value == null) {
			return "";
		}
		StringBuilder sb = new StringBuilder(value.length());
		for (int i = 0; i < value.length(); i++) {
			char c = value.charAt(i);
			switch (c) {
			case '\\':
				sb.append("\\\\");
				break;
			case '"':
				sb.append("\\\"");
				break;
			case '\b':
				sb.append("\\b");
				break;
			case '\f':
				sb.append("\\f");
				break;
			case '\n':
				sb.append("\\n");
				break;
			case '\r':
				sb.append("\\r");
				break;
			case '\t':
				sb.append("\\t");
				break;
			default:
				if (c < 0x20) {
					sb.append(String.format("\\u%04x", (int) c));
				} else {
					sb.append(c);
				}
				break;
			}
		}
		return sb.toString();
	}

	public static String formatFlatJsonObject(Map<String, String> entries, String lineSeparator) {
		String eol = (lineSeparator == null || lineSeparator.isEmpty()) ? "\n" : lineSeparator;
		if (entries == null || entries.isEmpty()) {
			return "{}" + eol;
		}
		StringBuilder sb = new StringBuilder();
		sb.append("{").append(eol);
		boolean first = true;
		for (Map.Entry<String, String> entry : entries.entrySet()) {
			if (!first) {
				sb.append(",").append(eol);
			}
			first = false;
			sb.append("  \"").append(escapeJson(entry.getKey())).append("\": \"")
					.append(escapeJson(entry.getValue())).append("\"");
		}
		sb.append(eol).append("}").append(eol);
		return sb.toString();
	}

	public static LinkedHashMap<String, String> parseFlatJsonObject(String json) {
		if (json == null) {
			throw new IllegalArgumentException("JSON content is null");
		}
		String input = json;
		if (!input.isEmpty() && input.charAt(0) == '\uFEFF') {
			input = input.substring(1);
		}
		Parser parser = new Parser(input);
		return parser.parseObject();
	}

	private static final class Parser {
		private final String input;
		private final int length;
		private int pos = 0;

		private Parser(String input) {
			this.input = input;
			this.length = input.length();
		}

		private LinkedHashMap<String, String> parseObject() {
			LinkedHashMap<String, String> map = new LinkedHashMap<>();
			skipWhitespace();
			expect('{');
			skipWhitespace();
			if (peek('}')) {
				pos++;
				skipWhitespace();
				ensureEof();
				return map;
			}
			while (true) {
				skipWhitespace();
				String key = parseString();
				skipWhitespace();
				expect(':');
				skipWhitespace();
				String value = parseString();
				map.put(key, value);
				skipWhitespace();
				if (peek(',')) {
					pos++;
					continue;
				}
				if (peek('}')) {
					pos++;
					break;
				}
				throw new IllegalArgumentException("Expected ',' or '}' at position " + pos);
			}
			skipWhitespace();
			ensureEof();
			return map;
		}

		private String parseString() {
			expect('"');
			StringBuilder sb = new StringBuilder();
			while (pos < length) {
				char c = input.charAt(pos++);
				if (c == '"') {
					return sb.toString();
				}
				if (c == '\\') {
					if (pos >= length) {
						throw new IllegalArgumentException("Unterminated escape sequence at end of JSON");
					}
					char esc = input.charAt(pos++);
					switch (esc) {
					case '"':
						sb.append('"');
						break;
					case '\\':
						sb.append('\\');
						break;
					case '/':
						sb.append('/');
						break;
					case 'b':
						sb.append('\b');
						break;
					case 'f':
						sb.append('\f');
						break;
					case 'n':
						sb.append('\n');
						break;
					case 'r':
						sb.append('\r');
						break;
					case 't':
						sb.append('\t');
						break;
					case 'u':
						if (pos + 4 > length) {
							throw new IllegalArgumentException("Incomplete unicode escape at position " + pos);
						}
						String hex = input.substring(pos, pos + 4);
						try {
							sb.append((char) Integer.parseInt(hex, 16));
						} catch (NumberFormatException e) {
							throw new IllegalArgumentException("Invalid unicode escape \\u" + hex, e);
						}
						pos += 4;
						break;
					default:
						throw new IllegalArgumentException("Invalid escape character '\\" + esc + "' at position " + (pos - 1));
					}
				} else if (c < 0x20) {
					throw new IllegalArgumentException("Unescaped control character in JSON string at position " + (pos - 1));
				} else {
					sb.append(c);
				}
			}
			throw new IllegalArgumentException("Unterminated JSON string");
		}

		private void skipWhitespace() {
			while (pos < length) {
				char c = input.charAt(pos);
				if (c == ' ' || c == '\t' || c == '\r' || c == '\n') {
					pos++;
				} else {
					break;
				}
			}
		}

		private boolean peek(char expected) {
			return pos < length && input.charAt(pos) == expected;
		}

		private void expect(char expected) {
			if (pos >= length || input.charAt(pos) != expected) {
				throw new IllegalArgumentException("Expected '" + expected + "' at position " + pos);
			}
			pos++;
		}

		private void ensureEof() {
			if (pos != length) {
				throw new IllegalArgumentException("Unexpected trailing content at position " + pos);
			}
		}
	}
}
