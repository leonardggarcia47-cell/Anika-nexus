---
name: "base-walletconnect-agent"
kind: "tool"
description: "Connects Muse to the Base network through a WalletConnect session approved by the user."
---

# Base WalletConnect Agent

## What It Does

This tool allows Muse, acting as an agent, to establish and manage a WalletConnect connection to the Base network. Its scope is connection management only: initiating a WalletConnect connection for Base, reporting whether that connection is active, and ending it when requested. It does not by itself authorize transactions, signatures, or spending.

## Operations

1. connect_to_base
   - Inputs: A request to connect Muse to the Base network via WalletConnect. No wallet credentials are supplied to the tool.
   - Returns: A pending-connection result for the user to approve in WalletConnect, followed by either a connected status for the Base network with a session reference, or an error if the connection is not approved or cannot be established.

2. get_connection_status
   - Inputs: The session reference returned by connect_to_base, if one exists.
   - Returns: The current status as connected, pending, disconnected, or not found, together with the network name when connected and an error description when the status cannot be confirmed.

3. disconnect
   - Inputs: The session reference for the active WalletConnect connection.
   - Returns: Confirmation that the connection has been disconnected, or an error if there is no active connection to disconnect.

4. cancel_connection_request
   - Inputs: The session reference or pending-connection reference for a connection that has not yet been approved.
   - Returns: Confirmation that the pending request has been cancelled, or an error if no pending request exists.

## Results and Errors

Successful operations return a clear status, the operation performed, the network name when a connection is active, and a session reference when one is available. Pending operations are reported as pending rather than connected until user approval is confirmed.

Errors are reported in plain language with the operation that failed and the reason category, such as user rejected the connection, the connection request expired or timed out, WalletConnect was unavailable, the connected network was not Base, or no active or pending session was found. Error results must not include wallet credentials or other sensitive secrets, and a failed connection must not be reported as successful.

## Guardrails

- The user must approve the WalletConnect connection before Muse may treat the Base network connection as active.
- The tool is limited to connecting, checking, cancelling, and disconnecting a Base network WalletConnect session; any action beyond connection management requires separate explicit user approval and is outside this tool's scope.
- If the resulting connection is not to the Base network, the tool must stop, report the mismatch, and not proceed as if connected to Base.
- Muse must not request, accept, or store seed phrases, private keys, passwords, or other wallet credentials.
- Muse must not automatically reconnect after a rejection, cancellation, or disconnection without the user's approval.
- When the user asks to disconnect, Muse must disconnect the active session and confirm the resulting status.
