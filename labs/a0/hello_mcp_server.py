"""
Hello-world MCP server.

An MCP server is a small program that offers TOOLS (functions an AI can call),
RESOURCES (data an AI can read) and PROMPTS (reusable templates) to any MCP client:
Claude Code, Cursor, Antigravity, Android Studio, Claude Desktop, or your own app.

Install:  pip install "mcp>=2"
Run:      python hello_mcp_server.py      (it then waits for a client on stdin/stdout)
Inspect:  npx @modelcontextprotocol/inspector python hello_mcp_server.py
"""
from datetime import datetime

from mcp.server.mcpserver import MCPServer  # on mcp 1.x: from mcp.server.fastmcp import FastMCP as MCPServer

server = MCPServer("hello-world", instructions="A tiny demo server: greetings and simple maths.")


# ---- TOOLS: functions the AI can call. The docstring and type hints become the tool's description and schema.
@server.tool()
def say_hello(name: str) -> str:
    """Greet a person by name."""
    return f"Hello, {name}! 👋 Greetings from your first MCP server."


@server.tool()
def add(a: int, b: int) -> int:
    """Add two whole numbers."""
    return a + b


@server.tool()
def current_time() -> str:
    """Return the server's current date and time."""
    return datetime.now().strftime("%Y-%m-%d %H:%M:%S")


# ---- RESOURCE: read-only data the AI (or user) can open, addressed by a URI.
@server.resource("hello://about")
def about() -> str:
    """What this server is."""
    return "hello-world MCP server: tools say_hello, add, current_time."


# ---- PROMPT: a reusable prompt template the client can offer to the user.
@server.prompt()
def welcome(team: str) -> str:
    """Write a short welcome message for a team."""
    return f"Write a two-line, friendly welcome message for the {team} team. Use say_hello for each person you mention."


if __name__ == "__main__":
    server.run()  # default transport: stdio (the client starts this process and talks over stdin/stdout)
