"""
Lab 0a · CHATBOT (Python)
A chatbot answers once per message. It remembers the conversation, but it cannot act:
you copy its code out and run it yourself.

Needs:  Python 3.10+ (standard library only, no pip install)
Key:    https://console.groq.com/keys, then
          macOS/Linux:  export GROQ_API_KEY="gsk_..."
          Windows PS:   $env:GROQ_API_KEY="gsk_..."
Run:    python chatbot.py          (type 'reset' to clear memory, 'exit' to quit)
Other:  any OpenAI-compatible server works, e.g. Foundry Local:
          GROQ_BASE_URL=http://localhost:PORT/v1  GROQ_MODEL=<model id>
"""
import json
import os
import sys
import urllib.error
import urllib.request

BASE_URL = os.environ.get("GROQ_BASE_URL", "https://api.groq.com/openai/v1")
MODEL = os.environ.get("GROQ_MODEL", "llama-3.3-70b-versatile")
API_KEY = os.environ.get("GROQ_API_KEY", "")
SYSTEM = "You are a helpful, concise assistant for an Android development team."


def chat(messages):
    """Send the whole conversation to the model and return its reply text."""
    body = json.dumps({"model": MODEL, "messages": messages, "temperature": 0.3}).encode()
    req = urllib.request.Request(BASE_URL + "/chat/completions", data=body, headers={
        "Authorization": "Bearer " + API_KEY,
        "Content-Type": "application/json",
        "User-Agent": "ai-android-lab/1.0",
    })
    try:
        with urllib.request.urlopen(req, timeout=120) as resp:
            return json.load(resp)["choices"][0]["message"]["content"]
    except urllib.error.HTTPError as e:
        sys.exit(f"API error {e.code}: {e.read().decode()}")


def main():
    if not API_KEY:
        sys.exit("Set GROQ_API_KEY first (https://console.groq.com/keys).")
    history = [{"role": "system", "content": SYSTEM}]  # the chatbot's only "state"
    print(f"Chatbot ({MODEL}). Type 'reset' to clear memory, 'exit' to quit.\n")

    while True:
        user = input("You: ").strip()
        if user.lower() in {"exit", "quit"}:
            break
        if user.lower() == "reset":
            history = history[:1]
            print("(memory cleared)\n")
            continue
        if not user:
            continue
        history.append({"role": "user", "content": user})
        reply = chat(history)  # one question in, one answer out. No tools, no loop.
        history.append({"role": "assistant", "content": reply})
        print(f"Bot: {reply}\n")


if __name__ == "__main__":
    main()
