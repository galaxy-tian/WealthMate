package com.example.advisor.ai.support;

public class StreamingThoughtFilter {

    private static final String OPEN_TAG = "<think>";
    private static final String CLOSE_TAG = "</think>";

    private final StringBuilder buffer = new StringBuilder();
    private boolean inThought;

    public String filterDelta(String input) {
        if (input == null || input.isEmpty()) {
            return "";
        }
        buffer.append(input);
        return drain(false);
    }

    public String finish() {
        return drain(true);
    }

    public static String filterComplete(String input) {
        StreamingThoughtFilter filter = new StreamingThoughtFilter();
        return filter.filterDelta(input) + filter.finish();
    }

    private String drain(boolean finishing) {
        StringBuilder output = new StringBuilder();
        while (buffer.length() > 0) {
            if (inThought) {
                int closeIndex = indexOfIgnoreCase(buffer, CLOSE_TAG);
                if (closeIndex >= 0) {
                    buffer.delete(0, closeIndex + CLOSE_TAG.length());
                    inThought = false;
                    continue;
                }
                int keep = finishing ? 0 : longestSuffixPrefix(buffer, CLOSE_TAG);
                buffer.delete(0, buffer.length() - keep);
                break;
            }

            int openIndex = indexOfIgnoreCase(buffer, OPEN_TAG);
            if (openIndex >= 0) {
                output.append(buffer, 0, openIndex);
                buffer.delete(0, openIndex + OPEN_TAG.length());
                inThought = true;
                continue;
            }

            int keep = finishing ? 0 : longestSuffixPrefix(buffer, OPEN_TAG);
            output.append(buffer, 0, buffer.length() - keep);
            buffer.delete(0, buffer.length() - keep);
            break;
        }
        return output.toString();
    }

    private static int indexOfIgnoreCase(StringBuilder source, String target) {
        int max = source.length() - target.length();
        for (int index = 0; index <= max; index++) {
            if (matchesAt(source, target, index)) {
                return index;
            }
        }
        return -1;
    }

    private static boolean matchesAt(StringBuilder source, String target, int start) {
        for (int index = 0; index < target.length(); index++) {
            if (Character.toLowerCase(source.charAt(start + index)) != target.charAt(index)) {
                return false;
            }
        }
        return true;
    }

    private static int longestSuffixPrefix(StringBuilder source, String target) {
        int max = Math.min(source.length(), target.length() - 1);
        for (int length = max; length > 0; length--) {
            boolean matches = true;
            for (int index = 0; index < length; index++) {
                char sourceChar = Character.toLowerCase(source.charAt(source.length() - length + index));
                if (sourceChar != target.charAt(index)) {
                    matches = false;
                    break;
                }
            }
            if (matches) {
                return length;
            }
        }
        return 0;
    }
}
