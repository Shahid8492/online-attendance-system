package com.shahid.attendance;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Minimal JSON helpers - enough for this project's flat request/response shapes. */
public final class Json {
    private Json() {}

    public static String esc(String s) {
        if (s == null) return "";
        return s.replace("\\", "\\\\").replace("\"", "\\\"")
                .replace("\n", "\\n").replace("\r", "\\r");
    }

    /** Read a string field: "field": "value" */
    public static String getString(String json, String field) {
        Matcher m = Pattern.compile("\"" + Pattern.quote(field) + "\"\\s*:\\s*\"([^\"]*)\"").matcher(json);
        return m.find() ? m.group(1) : null;
    }

    /** Split the objects inside a JSON array field, e.g. "records": [ {...}, {...} ] */
    public static List<String> getObjects(String json, String field) {
        List<String> objects = new ArrayList<>();
        int start = json.indexOf("\"" + field + "\"");
        if (start < 0) return objects;
        int open = json.indexOf('[', start);
        int close = json.lastIndexOf(']');
        if (open < 0 || close <= open) return objects;
        String array = json.substring(open + 1, close);
        Matcher m = Pattern.compile("\\{[^}]*\\}").matcher(array);
        while (m.find()) objects.add(m.group());
        return objects;
    }
}
