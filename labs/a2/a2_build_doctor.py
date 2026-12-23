# Task A2 · Build-doctor agent (LangChain create_agent)
# pip install -U langchain langchain-openai langchain-anthropic
import os
import subprocess
from pathlib import Path

from langchain.agents import create_agent
from langchain.chat_models import init_chat_model
from langchain_core.tools import tool
from langchain_openai import ChatOpenAI

REPO = Path(".").resolve()
ALLOWED_TASKS = {"assembleDebug", "testDebugUnitTest", "lint"}


@tool
def read_file(path: str) -> str:
    """Read a text file inside the repo, e.g. feature/cart/build.gradle.kts."""
    p = (REPO / path).resolve()
    if REPO not in p.parents and p != REPO:
        return "Refused: path is outside the repo."
    return p.read_text(encoding="utf-8", errors="replace")[:8000]


@tool
def run_gradle(module: str, task: str) -> str:
    """Run one allowed Gradle task (assembleDebug, testDebugUnitTest, lint) on a module like :feature:cart. Returns the last 80 lines of output."""
    if task not in ALLOWED_TASKS:
        return f"Refused: task must be one of {sorted(ALLOWED_TASKS)}."
    if not module.startswith(":"):
        return "Refused: module must look like :feature:cart."
    out = subprocess.run(["./gradlew", f"{module}:{task}", "--console=plain"],
                         cwd=REPO, capture_output=True, text=True, timeout=900)
    return "\n".join((out.stdout + out.stderr).splitlines()[-80:])


def pick_model():
    """Foundry Local if FOUNDRY_LOCAL_URL is set (see `foundry service status`), else a cloud model."""
    url = os.environ.get("FOUNDRY_LOCAL_URL")  # e.g. http://localhost:<port>/v1
    if url:
        return ChatOpenAI(base_url=url, api_key="not-needed",
                          model=os.environ["FOUNDRY_LOCAL_MODEL"])
    return init_chat_model("anthropic:claude-sonnet-4-6")  # needs ANTHROPIC_API_KEY


agent = create_agent(
    model=pick_model(),
    tools=[read_file, run_gradle],
    system_prompt=(
        "You are a build doctor for an Android app. Build or test the module, "
        "read the files the errors point to, find the root cause and explain "
        "the fix in under 10 lines. Do not invent files. You cannot edit code."
    ),
)

if __name__ == "__main__":
    result = agent.invoke({"messages": [{"role": "user",
        "content": "Why does :feature:cart fail its unit tests?"}]})
    print(result["messages"][-1].content)
