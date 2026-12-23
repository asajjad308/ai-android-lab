# Task A6 · Tiny eval: same cases, local model vs cloud model
# pip install -U langchain langchain-openai langchain-anthropic
import json
import os
import time

from langchain.chat_models import init_chat_model
from langchain_openai import ChatOpenAI

MODELS = {"cloud": init_chat_model("anthropic:claude-sonnet-4-6")}  # needs ANTHROPIC_API_KEY
if os.environ.get("FOUNDRY_LOCAL_URL"):  # see `foundry service status`
    MODELS["local"] = ChatOpenAI(base_url=os.environ["FOUNDRY_LOCAL_URL"], api_key="not-needed",
                                 model=os.environ["FOUNDRY_LOCAL_MODEL"])

# cases.json: [{"input": "...stack trace...", "must_mention": ["CartRepository", "null"]}, ...]
with open("cases.json", encoding="utf-8") as f:
    CASES = json.load(f)

for name, model in MODELS.items():
    passed, t0 = 0, time.time()
    for case in CASES:
        answer = model.invoke(f"Root cause of this Android crash in 5 lines:\n{case['input']}").content.lower()
        ok = all(word.lower() in answer for word in case["must_mention"])
        passed += ok
        print(f"[{name}] {'PASS' if ok else 'FAIL'}: {case['input'][:50]!r}")
    print(f"== {name}: {passed}/{len(CASES)} passed in {time.time() - t0:.1f}s\n")
