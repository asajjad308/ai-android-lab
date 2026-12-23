"""
Use the hello-world MCP server from your own Python code (this is what IDEs do for you).

Run:  python test_mcp_client.py
"""
import asyncio
import sys

from mcp import ClientSession, StdioServerParameters
from mcp.client.stdio import stdio_client

SERVER = StdioServerParameters(command=sys.executable, args=["hello_mcp_server.py"])


async def main():
    # 1. Start the server as a child process and connect over stdio
    async with stdio_client(SERVER) as (read, write):
        async with ClientSession(read, write) as session:
            await session.initialize()  # 2. Handshake: client and server agree on capabilities

            tools = await session.list_tools()  # 3. Discover what the server offers
            print("Tools:", [t.name for t in tools.tools])

            result = await session.call_tool("say_hello", {"name": "Android team"})  # 4. Call a tool
            print("say_hello ->", result.content[0].text)

            result = await session.call_tool("add", {"a": 20, "b": 22})
            print("add ->", result.content[0].text)

            about = await session.read_resource("hello://about")  # 5. Read a resource
            print("hello://about ->", about.contents[0].text)


if __name__ == "__main__":
    asyncio.run(main())
