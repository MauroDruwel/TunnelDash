#!/usr/bin/env python3
"""
TunnelDash Metadata Cleaner

This script clears all metadata from all Cloudflare tunnels in the specified account.
It removes the entire metadata object from each tunnel.

Requirements:
- Python 3.6+
- requests library (pip install requests)
- Cloudflare API token with Cloudflare Tunnel:Edit permissions

Usage:
1. Set your API token below
2. Run: python clear.py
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

def get_tunnels(account_id):
    """Fetch all tunnels for the account."""
    url = f"{BASE_URL}/accounts/{account_id}/cfd_tunnel"
    response = requests.get(url, headers=HEADERS)

    if response.status_code != 200:
        print(f"Error fetching tunnels: {response.status_code} - {response.text}")
        return None

    data = response.json()
    if not data.get("success"):
        print(f"API error: {data.get('errors', [])}")
        return None

    return data["result"]

def clear_tunnel_metadata(account_id, tunnel_id, tunnel_name):
    """Clear metadata for a specific tunnel."""
    url = f"{BASE_URL}/accounts/{account_id}/cfd_tunnel/{tunnel_id}"

    # Send empty metadata object to clear it
    payload = {
        "metadata": {}
    }

    response = requests.patch(url, headers=HEADERS, json=payload)

    if response.status_code == 200:
        data = response.json()
        if data.get("success"):
            print(f"Cleared metadata for tunnel: {tunnel_name} ({tunnel_id})")
            return True
        else:
            print(f"Failed to clear metadata for {tunnel_name}: {data.get('errors', [])}")
    else:
        print(f"HTTP error clearing metadata for {tunnel_name}: {response.status_code} - {response.text}")

    return False

def main():
    print("TunnelDash Metadata Cleaner")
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

    print(f"Fetching tunnels for account: {account_id}")

    # Get all tunnels
    tunnels = get_tunnels(account_id)
    if not tunnels:
        print("Failed to fetch tunnels")
        sys.exit(1)

    print(f"Found {len(tunnels)} tunnels")

    # Filter tunnels that have metadata
    tunnels_with_metadata = [t for t in tunnels if t.get("metadata")]

    if not tunnels_with_metadata:
        print("No tunnels found with metadata to clear")
        return

    print(f"Clearing metadata from {len(tunnels_with_metadata)} tunnels...")

    # Clear metadata from each tunnel
    cleared_count = 0
    for tunnel in tunnels_with_metadata:
        tunnel_id = tunnel["id"]
        tunnel_name = tunnel["name"]

        if clear_tunnel_metadata(account_id, tunnel_id, tunnel_name):
            cleared_count += 1

    print("\n" + "=" * 50)
    print(f"Successfully cleared metadata from {cleared_count}/{len(tunnels_with_metadata)} tunnels")

    if cleared_count < len(tunnels_with_metadata):
        print("Some tunnels failed to update. Check the errors above.")
        sys.exit(1)

if __name__ == "__main__":
    main()