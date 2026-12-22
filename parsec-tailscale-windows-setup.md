# Parsec 走 Tailscale 连接 —— Windows 主机端执行说明

> 这份文档交给 Windows 端 AI 执行。目标：让这台 Windows 作为 Parsec 被控端（host），
> 能被局域网外的 Mac 客户端通过 Tailscale 直连，解决 Mac 上的 `-6023 / -11010` 报错。
>
> **只做下面这些事，不要做额外改动。**

---

## 一、背景与已知事实（不要重新调查）

- 这台 Windows 主机名 `family`，Tailscale IP 为 `100.118.76.97`（若与下面不符，以本机实际为准）。
- 对端 Mac 客户端 `macbook-pro`，Tailscale IP `100.116.81.35`，本机 LAN 网段 `192.168.50.0/24`。
- Mac 上 Parsec 客户端反复报 `Client disconnected with status code: -6023 / -11010`，
  错误前只有来自 AWS 公网 STUN（如 35.169.37.243:3478）的回包。已确认两端 Tailscale 是**直连**
  （15ms），但 Parsec 没有使用 Tailscale 的 100.x 地址，而是在走公网打洞且失败。
- 已验证：**Mac 端开着 Tailscale、关着 Clash TUN、直接用 peer ID 连接仍然失败**。
- 修复原理：Parsec 会把 host 的**真实内网 IP（192.x）**传给客户端，客户端在物理网络上够不到它。
  让这台 Windows 把自己的内网网段作为 **Tailscale 子网路由**发布并由管理员批准，Mac 就会把到该
  网段的流量经 Tailscale 隧道送到这台机器，UDP 媒体流随之建立。

### 明确禁止的操作

- **不要**用 `tailscale up --reset`（会重置未指定的设置）。
- **不要**加 `--advertise-exit-node`（会把 `0.0.0.0/0` 发布出去，使本机成为整网出口，有风险且不必要）。
- **不要**改网卡跃点数 / 网络优先级（那是 Windows 作为 Parsec 客户端时才需要的）。
- **不要**改 Parsec 的 `app_force_relay`（强制走 Parsec 中继，正是失败的那条路）。
- **不要**关闭或整体放行 Windows 防火墙；如要放行，只针对 Tailscale / Parsec。
- **不要**改 Mac 端任何设置（不需要）。

---

## 二、执行步骤

### 第 1 步：确认 Tailscale 状态

用管理员 PowerShell 执行：

```powershell
$ts = (Get-Command tailscale -ErrorAction SilentlyContinue).Source
if (-not $ts) { $ts = "C:\Program Files\Tailscale\tailscale.exe" }
& $ts status
& $ts ip -4
```

预期：本机在线，Tailscale IPv4 为 `100.x.x.x`（应为 `100.118.76.97`）。若 `family` 离线，
先让用户在 Tailscale 客户端里连上，再继续。

### 第 2 步：找出当前正在使用的内网网段

```powershell
Get-NetIPConfiguration | Where-Object { $_.IPv4DefaultGateway -ne $null } | ForEach-Object {
  $a = $_.IPv4Address
  "{0}: {1}/{2}  (gateway {3})" -f $_.InterfaceAlias, $a.IPAddress, $a.PrefixLength, $_.IPv4DefaultGateway.NextHop
}
```

或用 `ipconfig /all` 找**带默认网关**的那块活动网卡，记下 IPv4 和子网掩码，换算成 CIDR：

- `192.168.1.116` + `255.255.255.0` → `192.168.1.0/24`
- `10.0.0.5` + `255.255.0.0` → `10.0.0.0/16`

把得到的 CIDR 记为 `<LAN_CIDR>`，把该网卡的具体 IPv4 记为 `<LAN_IP>`。

**冲突检查**：Mac 的 LAN 是 `192.168.50.0/24`。若 `<LAN_CIDR>` 也是 `192.168.50.0/24`，
本地直连路由会压过 Tailscale 子网路由，方案失效——**停下来报告冲突**，让用户决定改网段或改用 `/32`。

### 第 3 步：发布子网路由（只需这一条命令）

管理员 PowerShell：

```powershell
& $ts set --advertise-routes=<LAN_CIDR>
```

例如：`& $ts set --advertise-routes=192.168.1.0/24`

验证：

```powershell
& $ts debug prefs
```

预期看到 `"AdvertiseRoutes": ["192.168.1.0/24"]`。

说明：
- 用 `tailscale set`，不要用 `tailscale up`；`set` 只改这一项，持久生效且不会重置其它设置。
- **不需要**开启 IP 转发、不需要重启：客户端访问的是本机自己的 IP，属于本地交付，不经过本机转发。
- **不需要**在 Mac 端发布路由、不需要改网络服务顺序、不需要改 Parsec 配置文件。

### 第 4 步：让用户在 Tailscale 管理后台批准（AI 无法代做，必须交给用户）

告诉用户：

> 打开 `https://login.tailscale.com/admin/machines`，找到 `family`（100.118.76.97），
> 点 `...` → **Edit route settings** → 勾选 `<LAN_CIDR>` → **Save**。
> 建议同时把该机器的 **Disable key expiry** 打开。
>
> **只发布、不批准，客户端不会生效。**

等用户确认已批准后再继续。

### 第 5 步：验证（Windows 端可做的部分）

```powershell
& $ts status
& $ts debug prefs
```

预期：`family` 行出现 Subnets / 网段标记；`AdvertiseRoutes` 仍为 `<LAN_CIDR>`。

然后请用户在 Mac 端验证（Mac 端命令，仅让用户执行/转述）：

```bash
/usr/local/bin/tailscale ping 100.118.76.97
/usr/local/bin/tailscale ping <LAN_IP>
netstat -rn | grep <LAN_CIDR 的网络号，例如 192.168.1>
```

预期：两条 ping 都返回 `pong from family ... via <公网 endpoint>`；路由表中该网段指向 `utun4`。

### 第 6 步：重连 Parsec 并确认

让用户在两端重启 Parsec（macOS：菜单栏图标 → Quit，再打开；Windows：右下角图标 → Exit，再打开），
然后用原来的 Parsec peer ID `20983454` 连接。

成功标志：Mac 上 `~/.parsec/log.txt` 不再新增 `-6023 / -11010`，且能出画面。

---

## 三、回滚

```powershell
& $ts set --advertise-routes=
```

再到管理后台把该网段的批准取消。若之前为本项目改过任何其它设置，一并还原。

---

## 四、排障（按顺序检查，不要跳步）

1. **`tailscale ping <LAN_IP>` 不通** → 路由未批准，或 ACL 未放行该网段（默认全放行通常够用；
   自定义 ACL 需允许 `192.168.1.0/24:*` 之类）。
2. **Mac 路由表里没有该网段** → 客户端没有接受路由。Mac 上确认：
   `/usr/local/bin/tailscale debug prefs` 中 `RouteAll` 为 `true`；若为 `false`，
   执行 `/usr/local/bin/tailscale set --accept-routes`。
3. **仍报 -6023** → 确认 `family` 没休眠、Parsec 两端都重启过、没有设 `app_force_relay`、
   Windows 防火墙放行 Tailscale（UDP 41641）和 Parsec。
4. **换了网络环境** → 内网网段会变，需要重新执行第 2–4 步。
5. **仍失败且用户想走 Clash** → 两端 Clash 开 TUN（增强模式）+ 选支持 UDP 的节点（如 Hysteria2），
   但代理节点通常不接收对方主动打洞的 UDP，成功率不高，不要在此消耗太多时间。

---

## 五、给用户的最终回复模板

执行完第 3 步后，回复用户：

> Windows 端已发布子网路由 `<LAN_CIDR>`（`tailscale debug prefs` 已确认）。
> 现在需要你去 `login.tailscale.com/admin/machines` → `family` → Edit route settings
> 批准这个网段，然后两端重启 Parsec 再连。批准完告诉我，我继续验证。
