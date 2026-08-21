<p align="center">
  <img width="200" alt="TunnelDash Logo: A stylized burrowing gopher mascot" src="https://github.com/user-attachments/assets/dedf76d4-a803-4c8b-a0d9-100828202fd3" />
</p>

<h1 align="center">🕳️ TunnelDash</h1>
<p align="center"><b>A tiny dashboard for your Cloudflared Tunnels.</b></p>

<p align="center">
  <a href="#-screenshots">Screenshots</a> |
  <a href="#🚀-why-use-this">Why use this?</a> |
  <a href="#-setup">Setup</a> |
  <a href="#-api-permissions">Permissions</a> |
  <a href="#-how-it-works">How It Works</a>
</p>

Stop grepping through config files or memorizing hostnames. TunnelDash connects to the Cloudflare API, auto-detects your services (RDP, SSH, TCP), assigns them local ports, and generates the `cloudflared access` commands you actually need.

## 🚀 Why use this?

If you use Cloudflared Tunnels for infrastructure access, you know the pain of typing this out every time:
`cloudflared access ssh --hostname long-server-name.corp.com --url localhost:50000`

**TunnelDash handles the boilerplate.**

*   **Auto-Discovery:** Reads your tunnel ingress rules to find RDP, SSH, and TCP services.
*   **Port Management:** Automatically assigns and persists local ports (starting at 50000).
*   **Command Gen:** One-click copy for connection commands.
*   **Cloudflared Ready:** Easy paste into Termux for connection.

## 📸 Screenshots

| Online Tunnels | Outdated Tunnels | Offline Tunnels |
|---|---|---|
| <img width="300" alt="Dashboard showing healthy online tunnels" src="https://github.com/user-attachments/assets/c433e2a6-3847-43e3-a1d2-083631269bd3" /> | <img width="300" alt="Notification for outdated cloudflared versions" src="https://github.com/user-attachments/assets/83f6328b-0be5-4018-a465-dd1507ca5e08" /> | <img width="300" alt="Dashboard showing offline or inactive tunnels" src="https://github.com/user-attachments/assets/de7d27fb-5525-435f-ade0-4f9f9f6024f8" /> |
| <img width="300" alt="Individual tunnel card with protocol selection" src="https://github.com/user-attachments/assets/31482d48-2304-40cb-9cd8-5a17376338a8" /> | <img width="300" alt="Command copy confirmation snackbar" src="https://github.com/user-attachments/assets/1767e6cd-cb92-437e-8443-c2d77c9b52cc" /> | |

### Setup Screenshots

<table>
  <tr>
    <td><img width="300" alt="Initial welcome setup screen" src="https://github.com/user-attachments/assets/642c6d22-3b80-4e38-b994-501538588ceb" /></td>
    <td><img width="300" alt="Termux installation instructions" src="https://github.com/user-attachments/assets/4e4c6829-80d6-4d4a-ad3a-d81ff49f38c3" /></td>
    <td><img width="300" alt="Port range configuration" src="https://github.com/user-attachments/assets/0a5223bc-f198-43c7-987c-af1b7b7bcd25" /></td>
  </tr>
  <tr>
    <td><img width="300" alt="Cloudflare API Token entry" src="https://github.com/user-attachments/assets/19b0f1eb-fe33-4d35-84dd-35b85fadc302" /></td>
    <td><img width="300" alt="Setup completion success screen" src="https://github.com/user-attachments/assets/e32087fc-1e6a-4df3-ad9e-338add5e388d" /></td>
    <td></td> <!-- Empty cell for alignment -->
  </tr>
</table>

## 🛠️ Setup

1.  **Get a Cloudflare API Token** (see permissions below).
2.  **Run TunnelDash** and pass the token (env var, config, or flag).
3.  **Connect.**

### 🔐 API Permissions

You need a generic API token. Go to [Cloudflare Profile > API Tokens > Create Token](https://dash.cloudflare.com/profile/api-tokens) and use the **"Create Custom Token"** template.

**Required permissions:**

| Resource | Permission | Why? |
| :--- | :--- | :--- |
| **Account Settings** | `Read` | To find your Account ID automatically. |
| **Cloudflare Tunnel** | `Edit` | To read configs and save port assignments to metadata. |

*Note: If you only grant `Read` access to Tunnels, the app works but cannot persist your port assignments between sessions.*

## 🧠 How It Works

TunnelDash is a wrapper around the Cloudflare API. It just helps you organize the connection commands.

1.  **Fetch:** It pulls your tunnel list and configurations via the API.
2.  **Parse:** It looks at ingress rules (e.g., `rdp://localhost:3389`) to determine the service type.
3.  **Assign:** It assigns a unique local port (e.g., `50000`) to that hostname.
4.  **Persist:** It saves that port number back to the tunnel's metadata field in Cloudflare, so your ports stay consistent across devices.

### Endpoints Used
For those curious about what the app is doing:
*   `GET /accounts` (Auth check)
*   `GET /.../cfd_tunnel` (List tunnels)
*   `GET /.../configurations` (Read ingress rules)
*   `PATCH /.../cfd_tunnel` (Save port assignments)

## 🤝 Contributing

Found a bug? Want to add a feature? PRs are welcome.

---
*Built for people who love Cloudflared Tunnels but don't want to remember every cloudflared access command*
