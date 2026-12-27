package com.snack.etl.util;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * 从 classpath 读取 SQL 脚本并按分号切分语句。
 */
public final class SqlScripts {

    private SqlScripts() {
    }

    public static String readResource(String path) {
        InputStream in = SqlScripts.class.getResourceAsStream(path);
        if (in == null) {
            throw new IllegalStateException("classpath 中找不到 SQL 脚本：" + path);
        }
        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buffer = new byte[4096];
            int len;
            while ((len = in.read(buffer)) != -1) {
                out.write(buffer, 0, len);
            }
            return new String(out.toByteArray(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalStateException("读取 SQL 脚本失败：" + path, e);
        } finally {
            try {
                in.close();
            } catch (IOException ignored) {
                // ignore
            }
        }
    }

    public static List<String> splitStatements(String script) {
        StringBuilder cleaned = new StringBuilder();
        String[] lines = script.replace("\r\n", "\n").replace("\r", "\n").split("\n");
        for (String line : lines) {
            String trimmed = line.trim();
            if (trimmed.isEmpty() || trimmed.startsWith("--")) {
                continue;
            }
            cleaned.append(line).append('\n');
        }
        List<String> statements = new ArrayList<String>();
        for (String part : cleaned.toString().split(";")) {
            String stmt = part.trim();
            if (!stmt.isEmpty()) {
                statements.add(stmt);
            }
        }
        return statements;
    }
}
