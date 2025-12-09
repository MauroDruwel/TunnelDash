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

### Port Numbers

TunnelDash reads port numbers from tunnel metadata. To configure a port for a tunnel:

1. Add metadata to your tunnel configuration with the key `tunneldashPort`
2. Example tunnel metadata:
   ```json
   {
     "tunneldashPort": 3389
   }
   ```

### Supported Services

TunnelDash automatically detects the service type from your tunnel name:
- `rdp-tunnel` → RDP service
- `ssh-server` → SSH service
- `web-app` → WEB service

The service name is extracted from the part before the first dash or underscore.

## API Endpoints Used

- `GET /accounts` - Verify token and get account ID
- `GET /accounts/{account_id}/cfd_tunnel` - List cloudflared tunnels with metadata

No zones or DNS records are accessed, keeping the required permissions minimal.
