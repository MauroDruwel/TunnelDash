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

TunnelDash reads configuration from tunnel metadata. Add the following fields to your tunnel metadata:

1. **tunneldashPort** (required): The port number for the service
2. **tunneldashService** (required): The service type

Example tunnel metadata:
```json
{
  "tunneldashPort": 3389,
  "tunneldashService": "rdp"
}
```

### Supported Service Types

Configure the `tunneldashService` field with one of these values:
- `rdp` - Remote Desktop Protocol
- `ssh` - Secure Shell
- `tcp` - Generic TCP connection

The service type should match what you configured in your tunnel's ingress rules (e.g., `rdp://localhost:3389`).

## API Endpoints Used

- `GET /accounts` - Verify token and get account ID
- `GET /accounts/{account_id}/cfd_tunnel` - List cloudflared tunnels with metadata

No zones or DNS records are accessed, keeping the required permissions minimal.
