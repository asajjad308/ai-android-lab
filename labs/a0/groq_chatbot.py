"""
Simple terminal chatbot using Groq.

Install:  pip install groq
Key:      get one at https://console.groq.com/keys, then
          macOS/Linux:  export GROQ_API_KEY="gsk_..."
          Windows PS:   $env:GROQ_API_KEY="gsk_..."
Run:      python groq_chatbot.py        (type 'exit' to quit, 'reset' to clear memory)
"""
import os
import sys

from groq import Groq

MODEL = os.environ.get("GROQ_MODEL", "llama-3.3-70b-versatile")  # see console.groq.com/docs/models
SYSTEM = "You are a helpful, concise assistant for an Android development team."


def main():
    if not os.environ.get("GROQ_API_KEY"):
        sys.exit("Set GROQ_API_KEY first (https://console.groq.com/keys).")
    client = Groq()  # reads GROQ_API_KEY from the environment
    history = [{"role": "system", "content": SYSTEM}]  # the bot's memory for this session
    print(f"Groq chatbot ({MODEL}). Type 'exit' to quit, 'reset' to clear memory.\n")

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
        print("Bot: ", end="", flush=True)
        reply = ""
        stream = client.chat.completions.create(model=MODEL, messages=history,
                                                temperature=0.5, stream=True)
        for chunk in stream:  # print words as they arrive
            piece = chunk.choices[0].delta.content or ""
            reply += piece
            print(piece, end="", flush=True)
        print("\n")
        history.append({"role": "assistant", "content": reply})


if __name__ == "__main__":
    main()
