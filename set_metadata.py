#!/usr/bin/env python3
"""
TunnelDash Metadata Setter

This script sets metadata for a specific Cloudflare tunnel.
It updates the tunneldashPort object with hostname:port mappings.

Requirements:
- Python 3.6+
- requests library (pip install requests)
- Cloudflare API token with Cloudflare Tunnel:Edit permissions

Usage:
1. Set your API token below
2. Run: python set_metadata.py
3. Follow the prompts to enter tunnel ID and hostname:port
"""

import requests
import sys

# Configuration - UPDATE THIS VALUE
API_TOKEN = ""

# Cloudflare API base URL
BASE_URL = "https://api.cloudflare.com/client/v4"

# Headers for API requests
HEADERS = {
    "Authorization": f"Bearer {API_TOKEN}",
    "Content-Type": "application/json"
}

def get_account_id():
    """Fetch the account ID for the authenticated user."""
    url = f"{BASE_URL}/accounts"
    response = requests.get(url, headers=HEADERS)

    if response.status_code != 200:
        print(f"Error fetching accounts: {response.status_code} - {response.text}")
        return None

    data = response.json()
    if not data.get("success"):
        print(f"API error: {data.get('errors', [])}")
        return None

    accounts = data.get("result", [])
    if not accounts:
        print("No accounts found for this API token")
        return None

    # Use the first account (most users have only one)
    account = accounts[0]
    print(f"Using account: {account['name']} ({account['id']})")
    return account["id"]

def get_tunnel(account_id, tunnel_id):
    """Fetch a specific tunnel to check if it exists."""
    url = f"{BASE_URL}/accounts/{account_id}/cfd_tunnel/{tunnel_id}"
    response = requests.get(url, headers=HEADERS)

    if response.status_code != 200:
        print(f"Error fetching tunnel: {response.status_code} - {response.text}")
        return None

    data = response.json()
    if not data.get("success"):
        print(f"API error: {data.get('errors', [])}")
        return None

    return data["result"]

def set_tunnel_metadata(account_id, tunnel_id, hostname, port):
    """Set metadata for a specific tunnel."""
    url = f"{BASE_URL}/accounts/{account_id}/cfd_tunnel/{tunnel_id}"

    # Get existing tunnel to merge metadata
    tunnel = get_tunnel(account_id, tunnel_id)
    if not tunnel:
        print("Failed to fetch tunnel information")
        return False

    # Get existing tunneldashPort data or create empty
    existing_metadata = tunnel.get("metadata", {})
    existing_tunneldash = existing_metadata.get("tunneldashPort", {})

    # Update with new hostname:port
    updated_tunneldash = existing_tunneldash.copy()
    updated_tunneldash[hostname] = int(port)

    # Create payload
    payload = {
        "metadata": {
            "tunneldashPort": updated_tunneldash
        }
    }

    response = requests.patch(url, headers=HEADERS, json=payload)

    if response.status_code == 200:
        data = response.json()
        if data.get("success"):
            print(f"Successfully set metadata for tunnel: {hostname}:{port}")
            return True
        else:
            print(f"Failed to set metadata: {data.get('errors', [])}")
    else:
        print(f"HTTP error setting metadata: {response.status_code} - {response.text}")

    return False

def main():
    print("TunnelDash Metadata Setter")
    print("=" * 50)

    # Check configuration
    if API_TOKEN == "YOUR_API_TOKEN_HERE":
        print("Please set your API_TOKEN in the script")
        sys.exit(1)

    print("Fetching account information...")

    # Get account ID
    account_id = get_account_id()
    if not account_id:
        print("Failed to fetch account ID")
        sys.exit(1)

    # Get tunnel ID from user
    tunnel_id = input("Enter tunnel ID: ").strip()
    if not tunnel_id:
        print("Tunnel ID cannot be empty")
        sys.exit(1)

    # Get hostname:port from user
    hostname_port = input("Enter hostname:port (e.g., rdp-server.example.com:55000): ").strip()
    if not hostname_port or ":" not in hostname_port:
        print("Please enter hostname:port in format 'hostname:port'")
        sys.exit(1)

    try:
        hostname, port_str = hostname_port.split(":", 1)
        port = int(port_str)
        hostname = hostname.strip()
    except ValueError:
        print("Invalid port number")
        sys.exit(1)

    print(f"Setting metadata for tunnel {tunnel_id}: {hostname}:{port}")

    # Set the metadata
    if set_tunnel_metadata(account_id, tunnel_id, hostname, port):
        print("Metadata updated successfully!")
    else:
        print("Failed to update metadata")
        sys.exit(1)

if __name__ == "__main__":
    main()