package com.samarpit.sabha.util;

import java.util.HashMap;
import java.util.Map;

/**
 * Minimal, zero-dependency JSON parser for flat OAuth token & userinfo responses.
 */
public final class SimpleJson {

    private SimpleJson() {
    }

    public static Map<String, String> parseFlatObject(String json) {
        Map<String, String> result = new HashMap<>();
        if (json == null) {
            return result;
        }
        int len = json.length();
        int i = 0;

        while (i < len && json.charAt(i) != '{') {
            i++;
        }
        if (i >= len) {
            return result;
        }
        i++; // skip '{'

        while (i < len) {
            i = skipWs(json, i);
            if (i >= len || json.charAt(i) == '}') {
                break;
            }
            if (json.charAt(i) == ',') {
                i++;
                continue;
            }
            if (json.charAt(i) != '"') {
                break;
            }
            StringBuilder keyBuf = new StringBuilder();
            i = readString(json, i, keyBuf);
            i = skipWs(json, i);
            if (i >= len || json.charAt(i) != ':') {
                break;
            }
            i = skipWs(json, i + 1);
            if (i >= len) {
                break;
            }

            char ch = json.charAt(i);
            if (ch == '"') {
                StringBuilder valBuf = new StringBuilder();
                i = readString(json, i, valBuf);
                result.put(keyBuf.toString(), valBuf.toString());
            } else if (ch == '{' || ch == '[') {
                i = skipComposite(json, i);
            } else {
                int start = i;
                while (i < len && json.charAt(i) != ',' && json.charAt(i) != '}' && !Character.isWhitespace(json.charAt(i))) {
                    i++;
                }
                String raw = json.substring(start, i);
                if (!"null".equals(raw)) {
                    result.put(keyBuf.toString(), raw);
                }
            }
        }
        return result;
    }

    private static int skipWs(String s, int i) {
        while (i < s.length() && Character.isWhitespace(s.charAt(i))) {
            i++;
        }
        return i;
    }

    private static int readString(String s, int i, StringBuilder out) {
        i++; // skip opening '"'
        int len = s.length();
        while (i < len) {
            char c = s.charAt(i++);
            if (c == '"') {
                return i;
            }
            if (c == '\\' && i < len) {
                char esc = s.charAt(i++);
                switch (esc) {
                    case '"', '\\', '/' -> out.append(esc);
                    case 'b' -> out.append('\b');
                    case 'f' -> out.append('\f');
                    case 'n' -> out.append('\n');
                    case 'r' -> out.append('\r');
                    case 't' -> out.append('\t');
                    case 'u' -> {
                        if (i + 4 <= len) {
                            String hex = s.substring(i, i + 4);
                            try {
                                out.append((char) Integer.parseInt(hex, 16));
                            } catch (NumberFormatException ignored) {
                            }
                            i += 4;
                        }
                    }
                    default -> out.append(esc);
                }
            } else {
                out.append(c);
            }
        }
        return i;
    }

    private static int skipComposite(String s, int i) {
        int depth = 0;
        boolean inStr = false;
        int len = s.length();
        while (i < len) {
            char c = s.charAt(i++);
            if (inStr) {
                if (c == '\\' && i < len) {
                    i++;
                } else if (c == '"') {
                    inStr = false;
                }
            } else {
                if (c == '"') {
                    inStr = true;
                } else if (c == '{' || c == '[') {
                    depth++;
                } else if (c == '}' || c == ']') {
                    depth--;
                    if (depth == 0) {
                        return i;
                    }
                }
            }
        }
        return i;
    }
}
