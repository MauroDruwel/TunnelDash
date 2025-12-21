<think>**Assessing Natural Language**

I'm now zeroing in on the "less AI-generated" aspect of the request. The project name "TunnelDash" suggests a fast-paced or technical focus, so I'm thinking about how to reflect that in the language. I'm focusing on conciseness and incorporating more active voice and direct phrasing.


**Considering Revisions Now**

I'm now honing in on the "What TunnelDash Gives You" section. The bullet points feel a little stale. I'm aiming for a more direct and benefit-focused style, replacing generic phrases with action-oriented language. I'm also considering rephrasing the benefits to emphasize the user's experience.


**Deconstructing and Refining**

I'm presently breaking down the "Cloudflare API Token Setup" section. The current version is too verbose and reads like an instruction manual. I intend to strip away the formality and explain things in a more direct, pragmatic manner, focusing on the practical steps and eliminating unnecessary explanations about "Purpose" and "Permissions."


**Refining and Restructuring**

I'm now integrating the analyses to drive revisions. For "What TunnelDash Gives You," I'm thinking of "Key Features" as a more fitting header.  The focus will be on the core functionality, such as automatic port assignment, with clear, concise descriptions of the benefits for the user.  I'm also streamlining the "How it Works" section, potentially merging it with "Port Assignment" for a more direct explanation.


**Streamlining the Approach**

I'm now prioritizing the "tone check" phase, considering the use of "we" or a more direct, active voice throughout the text. I'm focusing on the language in each section to eliminate robotic phrasing, especially the "What TunnelDash Gives You" section. I'm eliminating generic words like "seamlessly" and "empower."


**Optimizing for Natural Language**

I am now focusing on the specific areas for revision identified in my analysis. I'm prioritizing the header and introductory sections, aiming for a direct, engaging tone. The current drafts are undergoing a critical review to eliminate repetitive phrasing and introduce more concise and impactful language.


</think>Here is a version that cuts the fluff, removes the robotic "marketing speak," and reads more like a tool written by a developer for developers.

***

<p align="center">
  <!-- Optional: replace with your own banner -->
  <!-- <img width="1280" alt="TunnelDash Banner" src="https://your.cdn/tunneldash-banner.png" /> -->
</p>

<h1 align="center">🕳️ TunnelDash</h1>
<p align="center"><b>A tiny dashboard for your Cloudflare Tunnels.</b></p>

<p align="center">
  <a href="#-setup">Setup</a> |
  <a href="#-how-it-works">How It Works</a> |
  <a href="#-api-permissions">Permissions</a> |
  <a href="#-screenshots">Screenshots</a>
</p>

Stop grepping through config files or memorizing hostnames. TunnelDash connects to the Cloudflare API, auto-detects your services (RDP, SSH, TCP), assigns them local ports, and generates the `cloudflared access` commands you actually need.

## 🚀 Why use this?

If you use Cloudflare Tunnels for infrastructure access, you know the pain of typing this out every time:
`cloudflared access rdp --hostname long-server-name.corp.com --url localhost:50000`

**TunnelDash handles the boilerplate.**

*   **Auto-Discovery:** Reads your tunnel ingress rules to find RDP, SSH, and TCP services.
*   **Port Management:** Automatically assigns and persists local ports (starting at 50000).
*   **Command Gen:** One-click copy for connection commands.
*   **Mobile Ready:** Runs great in Termux for on-the-go server access.

## 📸 Screenshots
<!-- <img width="300" alt="TunnelDash Dashboard" src="screenshots/dashboard.png" /> -->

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
*Built for people who love Cloudflare Tunnels but don't want to remember every cloudflared access command*