"""
Lab 0c · AGENTIC AI (Python)
A system built from agents and a workflow, with humans at the checkpoints that matter:

  PLANNER (one model call) -> HUMAN approves plan -> WORKER agent (tools; HUMAN approves every write)
      -> REVIEWER agent (read-only tools) -> APPROVED? done : back to WORKER with feedback (max 2 rounds)

Needs:  Python 3.10+ (standard library only), GROQ_API_KEY (see chatbot.py)
Run:    python agentic_ai.py                 (default goal, same as agent.py)
        python agentic_ai.py "your own goal"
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
MAX_STEPS = 10   # per agent run
MAX_ROUNDS = 2   # worker -> reviewer rounds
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

PLANNER = ("You are the PLANNER. Turn the goal into a numbered plan of at most 5 short steps "
           "for a coding agent that can list, read and write files. Reply with the plan only.")
WORKER = ("You are the WORKER, a coding agent. Follow the approved plan using the tools. Read a file before "
          "changing it. When done, stop calling tools and reply with a short report of what you changed.")
REVIEWER = ("You are the REVIEWER. Use the read-only tools to check the workspace against the goal. "
            "Do not trust the worker's report: read the files. Reply with exactly 'APPROVED' if the goal is met, "
            "otherwise 'CHANGES:' followed by a short list of what must change.")


# ---------- tools ----------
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
    # HUMAN CHECKPOINT: the agent proposes, a person decides
    print(f"\n--- WORKER wants to write {path} ---\n{content}\n--- end ---")
    if input("Allow this write? [y/n] ").strip().lower() != "y":
        return "DENIED by the human reviewer. Do not retry the same change; explain or try another approach."
    p = safe_path(path)
    p.parent.mkdir(parents=True, exist_ok=True)
    p.write_text(content, encoding="utf-8")
    return f"wrote {len(content)} characters to {path}"


TOOLS = {"list_files": list_files, "read_file": read_file, "write_file": write_file}


def tool(name, description, **params):
    return {"type": "function", "function": {"name": name, "description": description, "parameters": {
        "type": "object", "properties": {k: {"type": "string", "description": v} for k, v in params.items()},
        "required": list(params)}}}


READ_TOOLS = [
    tool("list_files", "List all files in the workspace."),
    tool("read_file", "Read a text file from the workspace.", path="Relative path, e.g. CartCalculator.kt"),
]
ALL_TOOLS = READ_TOOLS + [tool("write_file", "Create or overwrite a text file in the workspace.",
                               path="Relative path", content="The complete new file content")]


def run_tool(name, args):
    try:
        return str(TOOLS[name](**args))
    except Exception as e:
        return f"ERROR: {e}"


# ---------- model + agent loop (same loop as agent.py, now reusable per role) ----------
def chat(messages, tools=None):
    payload = {"model": MODEL, "messages": messages, "temperature": 0.2}
    if tools:
        payload["tools"] = tools
    req = urllib.request.Request(BASE_URL + "/chat/completions", data=json.dumps(payload).encode(), headers={
        "Authorization": "Bearer " + API_KEY, "Content-Type": "application/json", "User-Agent": "ai-android-lab/1.0"})
    try:
        with urllib.request.urlopen(req, timeout=120) as resp:
            return json.load(resp)["choices"][0]["message"]
    except urllib.error.HTTPError as e:
        sys.exit(f"API error {e.code}: {e.read().decode()}")


def run_agent(role, system, task, tools):
    messages = [{"role": "system", "content": system}, {"role": "user", "content": task}]
    for step in range(1, MAX_STEPS + 1):
        msg = chat(messages, tools)
        calls = msg.get("tool_calls") or []
        messages.append({"role": "assistant", "content": msg.get("content") or "", **({"tool_calls": calls} if calls else {})})
        if not calls:
            return msg.get("content") or ""
        for call in calls:
            name = call["function"]["name"]
            args = json.loads(call["function"]["arguments"] or "{}")
            allowed = {t["function"]["name"] for t in tools}
            result = run_tool(name, args) if name in allowed else f"ERROR: {name} is not allowed for {role}"
            print(f"  [{role} {step}] {name}({args.get('path', '')}) -> {result.splitlines()[0][:60] if result else ''}")
            messages.append({"role": "tool", "tool_call_id": call["id"], "content": result})
    return f"Stopped after {MAX_STEPS} steps without finishing."


# ---------- the workflow ----------
def main():
    if not API_KEY:
        sys.exit("Set GROQ_API_KEY first (https://console.groq.com/keys).")
    WORKSPACE.mkdir(exist_ok=True)
    if not (WORKSPACE / "CartCalculator.kt").exists():
        (WORKSPACE / "CartCalculator.kt").write_text(SEED, encoding="utf-8")
    goal = " ".join(sys.argv[1:]) or DEFAULT_GOAL
    print(f"Agentic AI ({MODEL})\nGoal: {goal}\n")

    # 1. PLANNER, then HUMAN CHECKPOINT on the plan
    feedback = ""
    while True:
        plan = chat([{"role": "system", "content": PLANNER},
                     {"role": "user", "content": goal + (f"\nHuman feedback on the last plan: {feedback}" if feedback else "")}])["content"]
        print(f"[PLANNER]\n{plan}\n")
        answer = input("Approve plan? [y = yes, n = stop, or type feedback] ").strip()
        if answer.lower() == "y":
            break
        if answer.lower() == "n":
            sys.exit("Stopped by human.")
        feedback = answer

    # 2. WORKER <-> REVIEWER rounds
    review = ""
    for rnd in range(1, MAX_ROUNDS + 1):
        print(f"\n=== Round {rnd}: WORKER ===")
        task = f"Goal: {goal}\n\nApproved plan:\n{plan}"
        if review:
            task += f"\n\nThe reviewer asked for these changes:\n{review}"
        report = run_agent("worker", WORKER, task, ALL_TOOLS)
        print(f"[WORKER report] {report}")

        print(f"\n=== Round {rnd}: REVIEWER ===")
        review = run_agent("reviewer", REVIEWER, f"Goal: {goal}\n\nWorker report: {report}", READ_TOOLS)
        print(f"[REVIEWER] {review}")
        if review.strip().upper().startswith("APPROVED"):
            print("\nDone: the reviewer approved the result.")
            return
    print(f"\nNot approved after {MAX_ROUNDS} rounds. A human should take over from here.")


if __name__ == "__main__":
    main()
