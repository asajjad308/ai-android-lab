"""
Groq chatbot that can USE the hello-world MCP server's tools.

How it works:
  1. Start the MCP server and list its tools.
  2. Give those tool descriptions to Groq.
  3. If Groq asks for a tool, call it on the MCP server and send the result back.
  4. Repeat until Groq answers in plain text.

Install:  pip install groq "mcp>=2"
Run:      python groq_mcp_chatbot.py      (needs GROQ_API_KEY; hello_mcp_server.py in the same folder)
Try:      "Say hello to Sara and Ali"   ·   "What is 1234 + 4321?"   ·   "What time is it?"
"""
import asyncio
import json
import os
import sys

from groq import Groq
from mcp import ClientSession, StdioServerParameters
from mcp.client.stdio import stdio_client

MODEL = os.environ.get("GROQ_MODEL", "llama-3.3-70b-versatile")
SERVER = StdioServerParameters(command=sys.executable, args=["hello_mcp_server.py"])
MAX_TOOL_ROUNDS = 5  # guardrail so a confused model can't loop forever


def to_groq_tools(mcp_tools):
    """Convert MCP tool definitions into the JSON-schema format Groq expects."""
    def schema(t):  # mcp 2.x calls it input_schema, mcp 1.x inputSchema
        return (getattr(t, "input_schema", None) or getattr(t, "inputSchema", None)
                or {"type": "object", "properties": {}})
    return [{"type": "function",
             "function": {"name": t.name, "description": t.description or "", "parameters": schema(t)}}
            for t in mcp_tools]


async def answer(client, session, tools, history):
    """One user turn: let the model call MCP tools until it gives a text answer."""
    for _ in range(MAX_TOOL_ROUNDS):
        resp = client.chat.completions.create(model=MODEL, messages=history, tools=tools, tool_choice="auto")
        msg = resp.choices[0].message
        if not msg.tool_calls:
            history.append({"role": "assistant", "content": msg.content or ""})
            return msg.content or ""

        history.append({"role": "assistant", "content": msg.content or "",
                        "tool_calls": [{"id": c.id, "type": "function",
                                        "function": {"name": c.function.name, "arguments": c.function.arguments}}
                                       for c in msg.tool_calls]})
        for call in msg.tool_calls:
            args = json.loads(call.function.arguments or "{}")
            print(f"  [tool] {call.function.name}({args})")
            result = await session.call_tool(call.function.name, args)
            text = "\n".join(getattr(c, "text", str(c)) for c in result.content)
            history.append({"role": "tool", "tool_call_id": call.id, "content": text})
    return "(stopped: too many tool calls)"


async def main():
    if not os.environ.get("GROQ_API_KEY"):
        sys.exit("Set GROQ_API_KEY first (https://console.groq.com/keys).")
    client = Groq()
    async with stdio_client(SERVER) as (read, write):
        async with ClientSession(read, write) as session:
            await session.initialize()
            tools = to_groq_tools((await session.list_tools()).tools)
            print(f"Connected to MCP server. Tools: {[t['function']['name'] for t in tools]}")
            print(f"Model: {MODEL}. Type 'exit' to quit.\n")
            history = [{"role": "system", "content": "You are a friendly assistant. Use the tools when they help."}]
            while True:
                user = input("You: ").strip()
                if user.lower() in {"exit", "quit"}:
                    break
                if user:
                    history.append({"role": "user", "content": user})
                    print("Bot:", await answer(client, session, tools, history), "\n")


if __name__ == "__main__":
    asyncio.run(main())
