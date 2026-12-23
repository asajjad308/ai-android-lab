# Task A4 · Release-notes workflow with memory and a human approval step (LangGraph)
# pip install -U langgraph langchain langchain-anthropic
import subprocess
from typing import TypedDict

from langchain.chat_models import init_chat_model
from langgraph.checkpoint.memory import InMemorySaver
from langgraph.graph import END, START, StateGraph
from langgraph.types import Command, interrupt

llm = init_chat_model("anthropic:claude-sonnet-4-6")


class Notes(TypedDict, total=False):
    since_tag: str
    commits: str
    draft: str
    feedback: str
    approved: bool


def collect(s: Notes):
    log = subprocess.run(["git", "log", f"{s['since_tag']}..HEAD", "--pretty=%s"],
                         capture_output=True, text=True).stdout
    return {"commits": log}


def write(s: Notes):
    prompt = ("Write Play Store release notes (max 500 characters, friendly, no ticket IDs) "
              f"from these commits:\n{s['commits']}")
    if s.get("feedback"):
        prompt += f"\n\nPrevious draft:\n{s['draft']}\nReviewer feedback: {s['feedback']}"
    return {"draft": llm.invoke(prompt).content}


def review(s: Notes):
    answer = interrupt({"draft": s["draft"], "ask": "Type 'ok' to approve, or write feedback."})
    if str(answer).strip().lower() == "ok":
        return {"approved": True}
    return {"approved": False, "feedback": answer}


def after_review(s: Notes):
    return END if s.get("approved") else "write"


g = StateGraph(Notes)
g.add_node("collect", collect)
g.add_node("write", write)
g.add_node("review", review)
g.add_edge(START, "collect")
g.add_edge("collect", "write")
g.add_edge("write", "review")
g.add_conditional_edges("review", after_review, ["write", END])
app = g.compile(checkpointer=InMemorySaver())  # memory: state survives the pause

if __name__ == "__main__":
    cfg = {"configurable": {"thread_id": "release-2.4.0"}}
    state = app.invoke({"since_tag": "v2.3.0"}, cfg)
    while "__interrupt__" in state:
        print("\n--- DRAFT ---\n" + state["__interrupt__"][0].value["draft"])
        state = app.invoke(Command(resume=input("\nok / feedback: ")), cfg)
    print("\nApproved:\n" + state["draft"])
