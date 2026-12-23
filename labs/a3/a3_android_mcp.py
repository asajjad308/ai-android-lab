# Task A3 · MCP server that gives ANY agent safe Android tools
# pip install -U "mcp>=2"      (on mcp 1.x use: from mcp.server.fastmcp import FastMCP)
import subprocess
from pathlib import Path

from mcp.server.mcpserver import MCPServer

REPO = Path(__file__).resolve().parent
ALLOWED_TASKS = {"assembleDebug", "testDebugUnitTest", "lint"}
server = MCPServer("android-tools", instructions="Safe Gradle and device tools for the ShopLite repo.")


@server.tool()
def gradle(module: str, task: str) -> str:
    """Run an allowed Gradle task (assembleDebug, testDebugUnitTest, lint) on a module like :feature:cart. Returns the last 80 lines."""
    if task not in ALLOWED_TASKS or not module.startswith(":"):
        return f"Refused. Module like :feature:cart, task one of {sorted(ALLOWED_TASKS)}."
    out = subprocess.run(["./gradlew", f"{module}:{task}", "--console=plain"],
                         cwd=REPO, capture_output=True, text=True, timeout=900)
    return "\n".join((out.stdout + out.stderr).splitlines()[-80:])


@server.tool()
def logcat_errors(lines: int = 200) -> str:
    """Return recent error-level Logcat lines from the connected emulator (max 500)."""
    lines = max(1, min(int(lines), 500))
    out = subprocess.run(["adb", "logcat", "-d", "*:E", "-t", str(lines)],
                         capture_output=True, text=True, timeout=60)
    return out.stdout[-12000:] or out.stderr or "No errors."


if __name__ == "__main__":
    server.run()  # stdio transport: the IDE starts and talks to this process
