<p align="center">
  <img width="1280" alt="TunnelDash Banner" src="https://github.com/user-attachments/assets/dedf76d4-a803-4c8b-a0d9-100828202fd3" />
</p>

<h1 align="center">🕳️ TunnelDash</h1>
<p align="center"><b>A tiny dashboard for your Cloudflared Tunnels.</b></p>

<p align="center">
  <a href="#-setup">Setup</a> |
  <a href="#-how-it-works">How It Works</a> |
  <a href="#-api-permissions">Permissions</a> |
  <a href="#-screenshots">Screenshots</a>
</p>

Stop grepping through config files or memorizing hostnames. TunnelDash connects to the Cloudflare API, auto-detects your services (RDP, SSH, TCP), assigns them local ports, and generates the `cloudflared access` commands you actually need.

## 🚀 Why use this?

If you use Cloudflared Tunnels for infrastructure access, you know the pain of typing this out every time:
`cloudflared access ssh --hostname long-server-name.corp.com --url localhost:50000`

**TunnelDash handles the boilerplate.**

*   **Auto-Discovery:** Reads your tunnel ingress rules to find RDP, SSH, and TCP services.
*   **Port Management:** Automatically assigns and persists local ports (starting at 50000).
*   **Command Gen:** One-click copy for connection commands.
*   **Cloudflared Ready:** Easy paste into termux for connection

## 📸 Screenshots

| | | |
|---|---|---|
| <img width="300" alt="Screenshot" src="https://github.com/user-attachments/assets/b116b101-843d-4384-836b-9a1bcc051926" /> | <img width="300" alt="Screenshot" src="https://github.com/user-attachments/assets/5b522241-856e-41a2-8b91-1d6b581744cc" /> | <img width="300" alt="Screenshot" src="https://github.com/user-attachments/assets/a3e2e2b7-98c1-453b-acab-b21a4162d479" /> |
| <img width="300" alt="Screenshot" src="https://github.com/user-attachments/assets/e6e6079f-4236-4eda-9182-518c44d3c6e7" /> | <img width="300" alt="Screenshot" src="https://github.com/user-attachments/assets/1767e6cd-cb92-437e-8443-c2d77c9b52cc" /> | |

### Setup Screenshots

| | | |
|---|---|---|
| <img width="300" alt="Screenshot" src="https://github.com/user-attachments/assets/642c6d22-3b80-4e38-b994-501538588ceb" /> | <img width="300" alt="Screenshot" src="https://github.com/user-attachments/assets/d65675bb-6293-420a-b5d8-f346911d11f7" /> | <img width="300" alt="Screenshot" src="https://github.com/user-attachments/assets/0a5223bc-f198-43c7-987c-af1b7b7bcd25" /> |
| <img width="300" alt="Screenshot" src="https://github.com/user-attachments/assets/22cbcbe3-1647-4cb1-ae0a-aabf7bb7f353" /> | <img width="300" alt="Screenshot" src="https://github.com/user-attachments/assets/4e4c6829-80d6-4d4a-ad3a-d81ff49f38c3" /> | <img width="300" alt="Screenshot" src="https://github.com/user-attachments/assets/19b0f1eb-fe33-4d35-84dd-35b85fadc302" /> |
| <img width="300" alt="Screenshot" src="https://github.com/user-attachments/assets/e32087fc-1e6a-4df3-ad9e-338add5e388d" /> | | |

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