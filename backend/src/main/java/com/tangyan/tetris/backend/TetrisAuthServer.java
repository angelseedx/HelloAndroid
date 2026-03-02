package com.tangyan.tetris.backend;

import com.sun.net.httpserver.Headers;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.StringJoiner;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class TetrisAuthServer {
    private static final int DEFAULT_PORT = 8080;
    private static final long SESSION_TTL_MS = 7L * 24L * 60L * 60L * 1000L;
    private static final Pattern JSON_STRING_FIELD_PATTERN =
            Pattern.compile("\"([^\"]+)\"\\s*:\\s*\"((?:\\\\.|[^\"])*)\"");

    private final HttpServer server;
    private final UserStore userStore = new UserStore();
    private final SessionStore sessionStore = new SessionStore(SESSION_TTL_MS);

    public TetrisAuthServer(int port) throws IOException {
        this.server = HttpServer.create(new InetSocketAddress(port), 0);
        this.server.createContext("/api/auth/register", this::handleRegister);
        this.server.createContext("/api/auth/login", this::handleLogin);
        this.server.createContext("/api/auth/me", this::handleMe);
        this.server.createContext("/api/auth/logout", this::handleLogout);
        this.server.createContext("/api/health", this::handleHealth);
        this.server.setExecutor(Executors.newCachedThreadPool());
    }

    public static void main(String[] args) throws IOException {
        int port = parsePort(args);
        TetrisAuthServer authServer = new TetrisAuthServer(port);
        authServer.start();
    }

    public void start() {
        server.start();
        System.out.println("TetrisAuthServer started on port " + server.getAddress().getPort());
    }

    private static int parsePort(String[] args) {
        if (args.length == 0) {
            return DEFAULT_PORT;
        }
        try {
            return Integer.parseInt(args[0]);
        } catch (NumberFormatException ignored) {
            return DEFAULT_PORT;
        }
    }

    private void handleRegister(HttpExchange exchange) throws IOException {
        if (!"POST".equalsIgnoreCase(exchange.getRequestMethod())) {
            sendMethodNotAllowed(exchange, "POST");
            return;
        }

        Map<String, String> payload = parseJsonStringFields(readRequestBody(exchange));
        String username = normalize(payload.get("username"));
        String password = normalize(payload.get("password"));

        if (!isValidUsername(username) || !isValidPassword(password)) {
            sendError(exchange, 400, "用户名或密码格式不合法");
            return;
        }

        String salt = PasswordHasher.newSalt();
        String hash = PasswordHasher.hash(password, salt);
        boolean created = userStore.createUser(username, salt, hash);
        if (!created) {
            sendError(exchange, 409, "用户名已存在");
            return;
        }

        SessionRecord session = sessionStore.create(username);
        Map<String, Object> response = new LinkedHashMap<>();
        response.put("token", session.token);
        response.put("username", session.username);
        response.put("expiresAt", session.expiresAt);
        sendJson(exchange, 201, response);
    }

    private void handleLogin(HttpExchange exchange) throws IOException {
        if (!"POST".equalsIgnoreCase(exchange.getRequestMethod())) {
            sendMethodNotAllowed(exchange, "POST");
            return;
        }

        Map<String, String> payload = parseJsonStringFields(readRequestBody(exchange));
        String username = normalize(payload.get("username"));
        String password = normalize(payload.get("password"));

        if (!isValidUsername(username) || !isValidPassword(password)) {
            sendError(exchange, 400, "用户名或密码格式不合法");
            return;
        }

        UserRecord userRecord = userStore.getUser(username);
        if (userRecord == null) {
            sendError(exchange, 401, "账号或密码错误");
            return;
        }

        String currentHash = PasswordHasher.hash(password, userRecord.salt);
        if (!currentHash.equals(userRecord.passwordHash)) {
            sendError(exchange, 401, "账号或密码错误");
            return;
        }

        SessionRecord session = sessionStore.create(username);
        Map<String, Object> response = new LinkedHashMap<>();
        response.put("token", session.token);
        response.put("username", session.username);
        response.put("expiresAt", session.expiresAt);
        sendJson(exchange, 200, response);
    }

    private void handleMe(HttpExchange exchange) throws IOException {
        if (!"GET".equalsIgnoreCase(exchange.getRequestMethod())) {
            sendMethodNotAllowed(exchange, "GET");
            return;
        }

        String token = extractBearerToken(exchange);
        if (token == null) {
            sendError(exchange, 401, "缺少登录凭据");
            return;
        }

        SessionRecord session = sessionStore.getValidSession(token);
        if (session == null) {
            sendError(exchange, 401, "登录状态已失效");
            return;
        }

        Map<String, Object> response = new LinkedHashMap<>();
        response.put("username", session.username);
        response.put("expiresAt", session.expiresAt);
        sendJson(exchange, 200, response);
    }

    private void handleLogout(HttpExchange exchange) throws IOException {
        if (!"POST".equalsIgnoreCase(exchange.getRequestMethod())) {
            sendMethodNotAllowed(exchange, "POST");
            return;
        }

        String token = extractBearerToken(exchange);
        if (token == null) {
            sendError(exchange, 401, "缺少登录凭据");
            return;
        }

        sessionStore.remove(token);
        Map<String, Object> response = new LinkedHashMap<>();
        response.put("message", "已退出登录");
        sendJson(exchange, 200, response);
    }

    private void handleHealth(HttpExchange exchange) throws IOException {
        if (!"GET".equalsIgnoreCase(exchange.getRequestMethod())) {
            sendMethodNotAllowed(exchange, "GET");
            return;
        }
        Map<String, Object> response = new LinkedHashMap<>();
        response.put("status", "ok");
        sendJson(exchange, 200, response);
    }

    private void sendMethodNotAllowed(HttpExchange exchange, String allowedMethod) throws IOException {
        exchange.getResponseHeaders().set("Allow", allowedMethod);
        sendError(exchange, 405, "请求方法不允许");
    }

    private void sendError(HttpExchange exchange, int statusCode, String message) throws IOException {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("error", message);
        sendJson(exchange, statusCode, payload);
    }

    private void sendJson(HttpExchange exchange, int statusCode, Map<String, Object> payload) throws IOException {
        String json = toJson(payload);
        byte[] body = json.getBytes(StandardCharsets.UTF_8);

        Headers headers = exchange.getResponseHeaders();
        headers.set("Content-Type", "application/json; charset=UTF-8");
        headers.set("Cache-Control", "no-store");
        exchange.sendResponseHeaders(statusCode, body.length);
        try (OutputStream outputStream = exchange.getResponseBody()) {
            outputStream.write(body);
        } finally {
            exchange.close();
        }
    }

    private String readRequestBody(HttpExchange exchange) throws IOException {
        InputStream requestBody = exchange.getRequestBody();
        if (requestBody == null) {
            return "";
        }
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(requestBody, StandardCharsets.UTF_8))) {
            StringBuilder builder = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) {
                builder.append(line);
            }
            return builder.toString();
        }
    }

    private String extractBearerToken(HttpExchange exchange) {
        List<String> values = exchange.getRequestHeaders().get("Authorization");
        if (values == null || values.isEmpty()) {
            return null;
        }
        String header = values.get(0);
        if (header == null || !header.startsWith("Bearer ")) {
            return null;
        }
        String token = header.substring("Bearer ".length()).trim();
        return token.isEmpty() ? null : token;
    }

    private String normalize(String value) {
        return value == null ? "" : value.trim();
    }

    private boolean isValidUsername(String username) {
        return username != null && username.matches("[a-zA-Z0-9_]{3,32}");
    }

    private boolean isValidPassword(String password) {
        return password != null && password.length() >= 6 && password.length() <= 64;
    }

    private Map<String, String> parseJsonStringFields(String json) {
        Map<String, String> result = new LinkedHashMap<>();
        if (json == null || json.isEmpty()) {
            return result;
        }

        Matcher matcher = JSON_STRING_FIELD_PATTERN.matcher(json);
        while (matcher.find()) {
            String key = matcher.group(1);
            String value = unescapeJsonString(matcher.group(2));
            result.put(key, value);
        }
        return result;
    }

    private String toJson(Map<String, Object> payload) {
        StringJoiner joiner = new StringJoiner(",", "{", "}");
        for (Map.Entry<String, Object> entry : payload.entrySet()) {
            joiner.add("\"" + escapeJson(entry.getKey()) + "\":" + valueToJson(entry.getValue()));
        }
        return joiner.toString();
    }

    private String valueToJson(Object value) {
        if (value == null) {
            return "null";
        }
        if (value instanceof Number || value instanceof Boolean) {
            return value.toString();
        }
        return "\"" + escapeJson(value.toString()) + "\"";
    }

    private String escapeJson(String input) {
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < input.length(); i++) {
            char ch = input.charAt(i);
            switch (ch) {
                case '\\':
                    out.append("\\\\");
                    break;
                case '"':
                    out.append("\\\"");
                    break;
                case '\n':
                    out.append("\\n");
                    break;
                case '\r':
                    out.append("\\r");
                    break;
                case '\t':
                    out.append("\\t");
                    break;
                default:
                    out.append(ch);
            }
        }
        return out.toString();
    }

    private String unescapeJsonString(String input) {
        StringBuilder out = new StringBuilder();
        boolean escaping = false;
        for (int i = 0; i < input.length(); i++) {
            char ch = input.charAt(i);
            if (escaping) {
                switch (ch) {
                    case '\\':
                        out.append('\\');
                        break;
                    case '"':
                        out.append('"');
                        break;
                    case 'n':
                        out.append('\n');
                        break;
                    case 'r':
                        out.append('\r');
                        break;
                    case 't':
                        out.append('\t');
                        break;
                    default:
                        out.append(ch);
                        break;
                }
                escaping = false;
                continue;
            }
            if (ch == '\\') {
                escaping = true;
            } else {
                out.append(ch);
            }
        }
        return out.toString();
    }

    private static class UserStore {
        private final ConcurrentHashMap<String, UserRecord> users = new ConcurrentHashMap<>();

        boolean createUser(String username, String salt, String hash) {
            UserRecord userRecord = new UserRecord(username, salt, hash);
            return users.putIfAbsent(username, userRecord) == null;
        }

        UserRecord getUser(String username) {
            return users.get(username);
        }
    }

    private static class SessionStore {
        private final ConcurrentHashMap<String, SessionRecord> sessions = new ConcurrentHashMap<>();
        private final long ttlMs;

        SessionStore(long ttlMs) {
            this.ttlMs = ttlMs;
        }

        SessionRecord create(String username) {
            cleanupExpired();
            long expiresAt = System.currentTimeMillis() + ttlMs;
            String token = UUID.randomUUID().toString().replace("-", "");
            SessionRecord sessionRecord = new SessionRecord(token, username, expiresAt);
            sessions.put(token, sessionRecord);
            return sessionRecord;
        }

        SessionRecord getValidSession(String token) {
            SessionRecord sessionRecord = sessions.get(token);
            if (sessionRecord == null) {
                return null;
            }
            if (sessionRecord.expiresAt < System.currentTimeMillis()) {
                sessions.remove(token);
                return null;
            }
            return sessionRecord;
        }

        void remove(String token) {
            sessions.remove(token);
        }

        private void cleanupExpired() {
            long now = System.currentTimeMillis();
            sessions.entrySet().removeIf(entry -> entry.getValue().expiresAt < now);
        }
    }

    private static class PasswordHasher {
        private static final SecureRandom SECURE_RANDOM = new SecureRandom();

        static String newSalt() {
            byte[] bytes = new byte[16];
            SECURE_RANDOM.nextBytes(bytes);
            return Base64.getEncoder().withoutPadding().encodeToString(bytes);
        }

        static String hash(String password, String salt) {
            try {
                MessageDigest digest = MessageDigest.getInstance("SHA-256");
                byte[] bytes = digest.digest((salt + ":" + password).getBytes(StandardCharsets.UTF_8));
                return toHex(bytes);
            } catch (NoSuchAlgorithmException e) {
                throw new IllegalStateException("SHA-256 algorithm missing", e);
            }
        }

        private static String toHex(byte[] bytes) {
            StringBuilder builder = new StringBuilder(bytes.length * 2);
            for (byte aByte : bytes) {
                builder.append(String.format("%02x", aByte));
            }
            return builder.toString();
        }
    }

    private static class UserRecord {
        private final String username;
        private final String salt;
        private final String passwordHash;

        UserRecord(String username, String salt, String passwordHash) {
            this.username = username;
            this.salt = salt;
            this.passwordHash = passwordHash;
        }
    }

    private static class SessionRecord {
        private final String token;
        private final String username;
        private final long expiresAt;

        SessionRecord(String token, String username, long expiresAt) {
            this.token = token;
            this.username = username;
            this.expiresAt = expiresAt;
        }
    }
}
