"""
Lab 0b · AGENT (Python)
An agent is a model working in a loop, with tools:
  1 GOAL -> 2 PLAN (model picks a step) -> 3 ACT (run a tool) -> 4 OBSERVE (result back) -> 5 DONE?

Needs:  Python 3.10+ (standard library only), GROQ_API_KEY (see chatbot.py)
Run:    python agent.py                      (uses the default goal below)
        python agent.py "your own goal"
Tools only touch files inside ./workspace. A buggy CartCalculator.kt is created there on first run.
"""
import json
import os
import sys
import urllib.error
import urllib.request
from pathlib import Path

BASE_URL = os.environ.get("GROQ_BASE_URL", "https://api.groq.com/openai/v1")
MODEL = os.environ.get("GROQ_MODEL", "llama-3.3-70b-versatile")
API_KEY = os.environ.get("GROQ_API_KEY", "")
MAX_STEPS = 10  # guardrail: an agent must always have a way to stop
WORKSPACE = Path("workspace").resolve()

DEFAULT_GOAL = ("CartCalculator.kt has a bug: total(listOf(10.0 to 2, 5.0 to 1), 10) should return 22.5. "
                "Find the root cause, fix it, then write FIX.md explaining the cause in two sentences.")

SEED = """// Cart total: sum of price * quantity, then apply a percent discount.
fun total(items: List<Pair<Double, Int>>, discountPercent: Int): Double {
    var sum = 0.0
    for ((price, qty) in items) sum += price + qty
    return sum - sum * discountPercent / 100.0
}
"""

SYSTEM = ("You are a coding agent for an Android team. Use the tools to inspect and change files "
          "in the workspace. Read a file before you change it. When the goal is met, stop calling "
          "tools and reply with a short report of what you changed.")


# ---------- tools: what the agent can DO ----------
def safe_path(path):
    p = (WORKSPACE / path).resolve()
    if not p.is_relative_to(WORKSPACE):
        raise ValueError("path is outside the workspace")
    return p


def list_files():
    return "\n".join(str(p.relative_to(WORKSPACE)) for p in WORKSPACE.rglob("*") if p.is_file()) or "(empty)"


def read_file(path):
    return safe_path(path).read_text(encoding="utf-8")


def write_file(path, content):
    p = safe_path(path)
    p.parent.mkdir(parents=True, exist_ok=True)
    p.write_text(content, encoding="utf-8")
    return f"wrote {len(content)} characters to {path}"


TOOLS = {"list_files": list_files, "read_file": read_file, "write_file": write_file}


def tool(name, description, **params):
    """Describe a tool in the JSON-schema format the model reads."""
    return {"type": "function", "function": {"name": name, "description": description, "parameters": {
        "type": "object", "properties": {k: {"type": "string", "description": v} for k, v in params.items()},
        "required": list(params)}}}


TOOL_SPECS = [
    tool("list_files", "List all files in the workspace."),
    tool("read_file", "Read a text file from the workspace.", path="Relative path, e.g. CartCalculator.kt"),
    tool("write_file", "Create or overwrite a text file in the workspace.",
         path="Relative path", content="The complete new file content"),
]


def run_tool(name, args):
    try:
        return str(TOOLS[name](**args))
    except Exception as e:  # errors go back to the model, so it can correct itself
        return f"ERROR: {e}"


# ---------- the model ----------
def chat(messages, tools):
    body = json.dumps({"model": MODEL, "messages": messages, "tools": tools, "temperature": 0.2}).encode()
    req = urllib.request.Request(BASE_URL + "/chat/completions", data=body, headers={
        "Authorization": "Bearer " + API_KEY, "Content-Type": "application/json", "User-Agent": "ai-android-lab/1.0"})
    try:
        with urllib.request.urlopen(req, timeout=120) as resp:
            return json.load(resp)["choices"][0]["message"]
    except urllib.error.HTTPError as e:
        sys.exit(f"API error {e.code}: {e.read().decode()}")


# ---------- the agent loop ----------
def run_agent(goal):
    messages = [{"role": "system", "content": SYSTEM}, {"role": "user", "content": goal}]  # 1 GOAL
    for step in range(1, MAX_STEPS + 1):
        msg = chat(messages, TOOL_SPECS)                                   # 2 PLAN: model picks the next step
        calls = msg.get("tool_calls") or []
        messages.append({"role": "assistant", "content": msg.get("content") or "", **({"tool_calls": calls} if calls else {})})
        if not calls:                                                      # 5 DONE: no more tool calls
            return msg.get("content") or "(no report)"
        for call in calls:
            name = call["function"]["name"]
            args = json.loads(call["function"]["arguments"] or "{}")
            result = run_tool(name, args)                                  # 3 ACT
            shown = ", ".join(f"{k}={str(v)[:30]!r}" for k, v in args.items())
            print(f"  [step {step}] {name}({shown}) -> {result.splitlines()[0][:70] if result else ''}")
            messages.append({"role": "tool", "tool_call_id": call["id"], "content": result})  # 4 OBSERVE
    return f"Stopped after {MAX_STEPS} steps without finishing."


def main():
    if not API_KEY:
        sys.exit("Set GROQ_API_KEY first (https://console.groq.com/keys).")
    WORKSPACE.mkdir(exist_ok=True)
    if not (WORKSPACE / "CartCalculator.kt").exists():
        (WORKSPACE / "CartCalculator.kt").write_text(SEED, encoding="utf-8")
    goal = " ".join(sys.argv[1:]) or DEFAULT_GOAL
    print(f"Agent ({MODEL})\nGoal: {goal}\n")
    print(f"\nReport: {run_agent(goal)}")


if __name__ == "__main__":
    main()
