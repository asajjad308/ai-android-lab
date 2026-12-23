# Task A7 (stretch) · Host the crash team on Amazon Bedrock AgentCore Runtime
# pip install -U bedrock-agentcore langgraph langchain langchain-aws
# On AWS, point a5_crash_team.py at a Bedrock model, e.g.
#   llm = init_chat_model("bedrock_converse:<model-id-your-account-can-use>")
from bedrock_agentcore.runtime import BedrockAgentCoreApp

from a5_crash_team import app as crash_team

app = BedrockAgentCoreApp()


@app.entrypoint
def invoke(payload):
    """AgentCore calls this with the request JSON, e.g. {"crash": "<stack trace>"}."""
    out = crash_team.invoke({"crash": payload.get("crash", "")})
    return {k: out.get(k) for k in ("triage", "test", "review")}


if __name__ == "__main__":
    app.run()  # local test: POST {"crash": "..."} to http://localhost:8080/invocations
