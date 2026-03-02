# Tetris Java Backend

纯 Java（JDK 自带 `HttpServer`）实现的登录注册后端，供 Android 端调用。

## 运行

```bash
cd backend
chmod +x run.sh
./run.sh
```

默认端口 `8080`，可传参指定端口：

```bash
./run.sh 9090
```

## 接口

### 1) 注册

- `POST /api/auth/register`
- Body:

```json
{"username":"demo_user","password":"123456"}
```

- 成功 `201`:

```json
{"token":"...","username":"demo_user","expiresAt":1760000000000}
```

### 2) 登录

- `POST /api/auth/login`
- Body:

```json
{"username":"demo_user","password":"123456"}
```

- 成功 `200`:

```json
{"token":"...","username":"demo_user","expiresAt":1760000000000}
```

### 3) 查询当前登录态

- `GET /api/auth/me`
- Header: `Authorization: Bearer <token>`

- 成功 `200`:

```json
{"username":"demo_user","expiresAt":1760000000000}
```

### 4) 退出登录

- `POST /api/auth/logout`
- Header: `Authorization: Bearer <token>`

- 成功 `200`:

```json
{"message":"已退出登录"}
```

### 5) 健康检查

- `GET /api/health`
- 成功 `200`:

```json
{"status":"ok"}
```

## 登录状态保持说明

- 后端在内存中保存 token 会话，默认 7 天有效期。
- Android 客户端将 token 保存在 `SharedPreferences`，应用重启后会自动调用 `/api/auth/me` 校验登录状态。
