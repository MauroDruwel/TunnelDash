# Cloudflare API Token Setup

This document explains how to create a Cloudflare API token with the required permissions for TunnelDash.

## Required Permissions

To use TunnelDash, your Cloudflare API token must have the following permissions:

### 1. Account Settings (Read)
- **Purpose**: Retrieve your Cloudflare account ID
- **Permission**: `Account.Account Settings:Read`
- **Used for**: Initial token verification and account discovery

### 2. Cloudflare Tunnel (Read)
- **Purpose**: List and view your cloudflared tunnels
- **Permission**: `Cloudflare Tunnel:Read` OR `Cloudflare One Connector: cloudflared:Read`
- **Used for**: Discovering available tunnels and their connection status

## Creating the API Token

1. Go to [Cloudflare Dashboard](https://dash.cloudflare.com/profile/api-tokens)
2. Click "Create Token"
3. Choose "Create Custom Token"
4. Configure the token:
   - **Token name**: TunnelDash
   - **Permissions**:
     - Account → Account Settings → Read
     - Account → Cloudflare Tunnel → Read
   - **Account Resources**: 
     - Include → All accounts (or select specific account)
   - **Zone Resources**: Not needed
5. Click "Continue to summary"
6. Review and click "Create Token"
7. Copy the token (you won't be able to see it again!)

## Tunnel Configuration

### Metadata Fields

TunnelDash reads the port configuration from tunnel metadata. Add the following field to your tunnel metadata:

- **tunneldashPort** (required): The port number for the local service

Example tunnel metadata:
```json
{
  "tunneldashPort": 3389
}
```

### Service Type Detection

The service type (RDP, SSH, TCP, etc.) is automatically detected from your tunnel's ingress rules. For example:
- `rdp://localhost:3389` → Detected as RDP
- `ssh://localhost:22` → Detected as SSH
- `tcp://localhost:8080` → Detected as TCP

No additional configuration needed!

## API Endpoints Used

- `GET /accounts` - Verify token and get account ID
- `GET /accounts/{account_id}/cfd_tunnel` - List cloudflared tunnels with metadata
- `GET /accounts/{account_id}/cfd_tunnel/{tunnel_id}/configurations` - Get tunnel ingress rules to detect service type

No zones or DNS records are accessed, keeping the required permissions minimal.
