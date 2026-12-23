# Task A5 · Multi-agent system: a supervisor routes a crash to specialist agents (LangGraph)
# pip install -U langgraph langchain langchain-anthropic
from typing import TypedDict

from langchain.chat_models import init_chat_model
from langgraph.graph import END, START, StateGraph

llm = init_chat_model("anthropic:claude-sonnet-4-6")
SPECIALISTS = ["triager", "test_writer", "reviewer"]


class Case(TypedDict, total=False):
    crash: str
    triage: str
    test: str
    review: str
    next: str
    steps: int


def supervisor(s: Case):
    steps = s.get("steps", 0) + 1
    if steps > 6:  # guardrail: never loop forever
        return {"next": "done", "steps": steps}
    have = {k: bool(s.get(k)) for k in ("triage", "test", "review")}
    reply = llm.invoke(
        "You manage an Android crash team: triager (root cause), test_writer "
        "(failing JUnit test), reviewer (checks test matches cause). "
        f"Work done so far: {have}. Reply with ONE word: triager, test_writer, reviewer or done."
    ).content.strip().lower()
    choice = next((w for w in SPECIALISTS + ["done"] if w in reply), "done")
    return {"next": choice, "steps": steps}


def triager(s: Case):
    return {"triage": llm.invoke(f"Root cause of this Android crash, file and line, 5 lines max:\n{s['crash']}").content}


def test_writer(s: Case):
    return {"test": llm.invoke(f"Write one JUnit 4 + mockito-kotlin test that fails for this cause:\n{s['triage']}").content}


def reviewer(s: Case):
    return {"review": llm.invoke(f"Does this test prove this cause? Answer yes/no + 2 lines.\nCause:\n{s['triage']}\nTest:\n{s['test']}").content}


g = StateGraph(Case)
g.add_node("supervisor", supervisor)
for name, fn in [("triager", triager), ("test_writer", test_writer), ("reviewer", reviewer)]:
    g.add_node(name, fn)
    g.add_edge(name, "supervisor")  # every specialist reports back to the supervisor
g.add_edge(START, "supervisor")
g.add_conditional_edges("supervisor", lambda s: s["next"],
                        {"triager": "triager", "test_writer": "test_writer",
                         "reviewer": "reviewer", "done": END})
app = g.compile()

if __name__ == "__main__":
    out = app.invoke({"crash": open("crash.txt").read()})
    for k in ("triage", "test", "review"):
        print(f"\n=== {k.upper()} ===\n{out.get(k, '(not run)')}")
