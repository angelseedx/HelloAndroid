# Android 俄罗斯方块 + Java 登录后端

这个仓库现在包含两个部分：

1. **Android 客户端**（`app/`）
   - 登录/注册页面
   - 登录成功后进入俄罗斯方块游戏页面
   - 本地使用 `SharedPreferences` 保存 token，实现登录状态保留
2. **Java 后端**（`backend/`）
   - `POST /api/auth/register` 注册
   - `POST /api/auth/login` 登录
   - `GET /api/auth/me` 登录态校验
   - `POST /api/auth/logout` 退出登录

## 启动后端

```bash
cd backend
chmod +x run.sh
./run.sh
```

默认监听 `8080`。

## Android 端与后端地址

Android 工程中后端地址写在：

- `app/build.gradle` -> `buildConfigField "String", "AUTH_BASE_URL", "\"http://10.0.2.2:8080\""`

`10.0.2.2` 是 Android 模拟器访问宿主机 `localhost` 的标准地址。

## 登录状态保留机制

1. 登录/注册成功后，后端返回 token。
2. 客户端将 token 与用户名写入 `SharedPreferences`。
3. App 下次启动时自动调用 `/api/auth/me` 校验 token。
4. 校验通过则自动进入游戏；失败则回到登录页。
