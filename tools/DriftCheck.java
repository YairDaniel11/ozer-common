import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * בדיקת סטייה של הקוד המשותף.
 *
 *   java tools/DriftCheck.java <תיקיית ozer-common> <מאגר אפליקציה> [--sync]
 *
 * לכל קובץ ב-src/ של ozer-common שיש לו קובץ באותו שם במאגר (בכל מקום תחת app/src/main/java),
 * משווה את התוכן אחרי שמסירים הערות, את שורת ה-package ורווחים. קובץ שאין לאפליקציה - מדולג
 * (לא כל אפליקציה צריכה את כל הקוד המשותף).
 * יוצא עם 1 אם יש קובץ שסטה. עם --sync: מעתיק את הגרסה המשותפת לקובץ של האפליקציה, עם ה-package שלה.
 * Java 11 ומעלה, בלי תלויות (java מריץ קובץ מקור יחיד ישירות).
 */
public final class DriftCheck {
    public static void main(String[] args) throws IOException {
        if (args.length < 2) {
            System.err.println("usage: java DriftCheck.java <ozer-common> <app-repo> [--sync]");
            System.exit(2);
        }
        Path common = Paths.get(args[0], "src");
        Path appSrc = Paths.get(args[1], "app", "src", "main", "java");
        boolean sync = args.length > 2 && "--sync".equals(args[2]);
        List<Path> canon;
        try (Stream<Path> s = Files.list(common)) {
            canon = s.filter(p -> p.toString().endsWith(".java")).sorted().collect(Collectors.toList());
        }
        List<Path> appFiles;
        try (Stream<Path> s = Files.walk(appSrc)) {
            appFiles = s.filter(p -> p.toString().endsWith(".java")).collect(Collectors.toList());
        }
        int checked = 0;
        List<String> drifted = new ArrayList<>();
        for (Path c : canon) {
            String name = c.getFileName().toString();
            for (Path a : appFiles) {
                if (!a.getFileName().toString().equals(name)) continue;
                checked++;
                String canonText = read(c), appText = read(a);
                if (normalize(canonText).equals(normalize(appText))) {
                    System.out.println("ok      " + appSrc.relativize(a));
                    continue;
                }
                if (sync) {
                    String pkg = packageOf(appText);
                    Files.write(a, withPackage(canonText, pkg).getBytes(StandardCharsets.UTF_8));
                    System.out.println("synced  " + appSrc.relativize(a));
                } else {
                    drifted.add(appSrc.relativize(a).toString());
                    System.out.println("DRIFT   " + appSrc.relativize(a) + "  (" + firstDifference(canonText, appText) + ")");
                }
            }
        }
        System.out.println(checked + " shared files checked, " + drifted.size() + " drifted.");
        if (!drifted.isEmpty()) {
            System.out.println("To fix: change the file in ozer-common (and its other copies), or run with --sync.");
            System.exit(1);
        }
    }

    static String read(Path p) throws IOException {
        String s = new String(Files.readAllBytes(p), StandardCharsets.UTF_8);
        return s.startsWith("﻿") ? s.substring(1) : s;
    }

    static final Pattern PACKAGE = Pattern.compile("(?m)^\\s*package\\s+([A-Za-z0-9_.]+)\\s*;");

    static String packageOf(String text) {
        Matcher m = PACKAGE.matcher(stripComments(text));
        if (!m.find()) throw new IllegalStateException("no package line");
        return m.group(1);
    }

    static String withPackage(String canonText, String pkg) {
        Matcher m = PACKAGE.matcher(canonText);
        if (!m.find()) throw new IllegalStateException("no package line in canonical file");
        return canonText.substring(0, m.start(1)) + pkg + canonText.substring(m.end(1));
    }

    /** בלי הערות, בלי package, וכל רצף רווחים = רווח אחד. */
    static String normalize(String text) {
        String s = PACKAGE.matcher(stripComments(text)).replaceFirst("");
        return s.replaceAll("\\s+", " ").trim();
    }

    /** מסיר הערות // ו-/* *\/ מחוץ למחרוזות ולתווים. */
    static String stripComments(String s) {
        StringBuilder out = new StringBuilder(s.length());
        int i = 0, n = s.length();
        while (i < n) {
            char c = s.charAt(i);
            if (c == '"' && s.startsWith("\"\"\"", i)) { // text block
                int end = s.indexOf("\"\"\"", i + 3);
                end = end < 0 ? n : end + 3;
                out.append(s, i, end);
                i = end;
            } else if (c == '"' || c == '\'') {
                int j = i + 1;
                while (j < n && s.charAt(j) != c) {
                    if (s.charAt(j) == '\\') j++;
                    j++;
                }
                j = Math.min(j + 1, n);
                out.append(s, i, j);
                i = j;
            } else if (c == '/' && i + 1 < n && s.charAt(i + 1) == '/') {
                while (i < n && s.charAt(i) != '\n') i++;
            } else if (c == '/' && i + 1 < n && s.charAt(i + 1) == '*') {
                int end = s.indexOf("*/", i + 2);
                i = end < 0 ? n : end + 2;
                out.append(' ');
            } else {
                out.append(c);
                i++;
            }
        }
        return out.toString();
    }

    /** תיאור קצר של המקום הראשון שבו הגרסאות נפרדות (אחרי נרמול). */
    static String firstDifference(String a, String b) {
        String x = normalize(a), y = normalize(b);
        int i = 0;
        while (i < x.length() && i < y.length() && x.charAt(i) == y.charAt(i)) i++;
        int from = Math.max(0, i - 30);
        return "ozer-common: …" + x.substring(from, Math.min(x.length(), i + 40))
                + "… | app: …" + y.substring(from, Math.min(y.length(), i + 40)) + "…";
    }
}
