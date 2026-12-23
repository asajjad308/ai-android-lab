# Run a small LLM locally on macOS (from Hugging Face) and connect the labs

Run an open model from Hugging Face on your Mac, then point the workshop programs at it instead of Groq.
No API key and no internet once the model is downloaded, and your code never leaves the laptop.

Every program in this repo talks to an **OpenAI-compatible** `/v1/chat/completions` endpoint. A local server that
speaks the same API is a drop-in replacement: you change environment variables, not code.

```
Hugging Face  --download once-->  llama-server on your Mac  <--HTTP-->  Lab 0 / A0 / A2 / A6 programs
                                  http://localhost:8080/v1
```

## 1. What you need

- A Mac with **Apple silicon** (M1 or later). Intel Macs work with llama.cpp but are much slower.
- **Homebrew**: https://brew.sh
- Free disk and memory for the model you pick:

| Model on Hugging Face | Download | Mac memory | Good for |
|---|---|---|---|
| `Qwen/Qwen2.5-1.5B-Instruct-GGUF` | 1.1 GB | 8 GB | Lab 0a chatbot |
| `Qwen/Qwen2.5-3B-Instruct-GGUF` | 2.1 GB | 8 GB | chatbot, simple agent (start here) |
| `bartowski/Qwen2.5-7B-Instruct-GGUF` | 4.7 GB | 16 GB | agent and agentic AI (most reliable tool calls) |

Sizes are the `Q4_K_M` files (4-bit, the usual quality/size trade-off). Qwen 2.5 models support tool calling,
which the agent labs need, and are not gated, so no Hugging Face login is required.

> Small models are much weaker than Groq's 70B model. A 1.5B or 3B model chats fine but may loop or skip
> tool calls in Lab 0b/0c. If that happens, move up to the 7B model. That is a useful lesson in itself:
> agents need stronger models than chatbots.

## 2. Option A (recommended): llama.cpp

llama.cpp downloads models straight from Hugging Face, uses the Mac GPU (Metal) automatically, and serves an
OpenAI-compatible API with tool calling.

```bash
brew install llama.cpp

# Downloads the model from Hugging Face on first run (cached in ~/Library/Caches/llama.cpp), then serves it
llama-server -hf Qwen/Qwen2.5-3B-Instruct-GGUF:Q4_K_M --jinja -c 8192 --port 8080
```

- `-hf repo:QUANT` picks the Hugging Face repo and the quantization.
- `--jinja` uses the model's own chat template. **Required for tool calls** (Lab 0b, 0c, A0 MCP chatbot, A2).
- `-c 8192` is the context size in tokens. The agents send whole files, so do not go lower.
- Leave this terminal open. Stop the server with `Ctrl+C`.

For the 7B model: `llama-server -hf bartowski/Qwen2.5-7B-Instruct-GGUF:Q4_K_M --jinja -c 8192 --port 8080`

### Check it works

Open http://localhost:8080 for a built-in chat page, or from a second terminal:

```bash
curl http://localhost:8080/v1/chat/completions \
  -H "Content-Type: application/json" \
  -d '{"model":"local","messages":[{"role":"user","content":"Say hi to the Android team"}]}'
```

You should get JSON with `"choices":[{"message":{"role":"assistant","content":"..."}}]`.

## 3. Option B: MLX (Apple's own framework)

MLX is often the fastest on Apple silicon. Models come from the `mlx-community` organisation on Hugging Face.

```bash
python3 -m venv ~/mlx-env && source ~/mlx-env/bin/activate
pip install -U mlx-lm
mlx_lm.server --model mlx-community/Qwen2.5-3B-Instruct-4bit --port 8080
```

Set `GROQ_MODEL=mlx-community/Qwen2.5-3B-Instruct-4bit` (MLX uses the model name you send). Tool-call support
in `mlx_lm.server` depends on the mlx-lm version: if the agent never calls a tool, use Option A for Lab 0b/0c.

## 4. Option C: Ollama, pulling from Hugging Face

```bash
brew install ollama
ollama serve                      # leave running (or start the Ollama app)
ollama pull hf.co/Qwen/Qwen2.5-3B-Instruct-GGUF:Q4_K_M
```

Ollama's OpenAI-compatible endpoint is `http://localhost:11434/v1`, and the model name is the full
`hf.co/Qwen/Qwen2.5-3B-Instruct-GGUF:Q4_K_M`.

## 5. Connect the labs

In the terminal where you run a lab (not the server terminal):

```bash
export GROQ_BASE_URL=http://localhost:8080/v1     # Ollama: http://localhost:11434/v1
export GROQ_API_KEY=local                          # any non-empty value: local servers ignore it
export GROQ_MODEL=qwen2.5-3b                        # llama-server ignores it; MLX/Ollama need the real name
```

These stay set only in that terminal. Put them in `~/.zshrc` to keep them, and `unset GROQ_BASE_URL` to go
back to Groq.

### Lab 0: chatbot, agent, agentic AI (all three languages)

Nothing to change, just run as usual:

```bash
python labs/l0/python/agent.py
cd labs/l0/kotlin && ./gradlew run -q --console=plain -Pmain=AgentKt
dotnet run labs/l0/csharp/agent.cs
```

### A0 Kotlin chatbots (`labs/a0-kotlin`)

`Groq.kt` reads `GROQ_BASE_URL`, so the same three variables work:

```bash
cd labs/a0-kotlin
./gradlew run -q --console=plain -Pmain=GroqChatbotKt
```

### A0 Python chatbots (`labs/a0/groq_chatbot.py`, `groq_mcp_chatbot.py`)

The Groq SDK always calls `/openai/v1/...`, which local servers do not serve. Swap it for the OpenAI SDK
(the calls are identical):

```bash
pip install openai
```

```python
# replace:  from groq import Groq   and   client = Groq()
from openai import OpenAI
client = OpenAI(base_url=os.environ["GROQ_BASE_URL"], api_key=os.environ["GROQ_API_KEY"])
```

### A2 build doctor and A6 eval (LangChain)

These already support a local OpenAI-compatible server through the Foundry Local variables:

```bash
export FOUNDRY_LOCAL_URL=http://localhost:8080/v1
export FOUNDRY_LOCAL_MODEL=qwen2.5-3b
python labs/a2/a2_build_doctor.py
python labs/a6/a6_eval.py          # compares the local model with the cloud model on your cases
```

### What a local model does not replace

Claude Code, Cursor, Antigravity and Android Studio keep using their own models. The local LLM powers
**your own programs**: the chatbots, agents and MCP clients you build in these labs.

## 6. Troubleshooting

| Problem | Fix |
|---|---|
| `Connection refused` | The server is not running, or it is on another port. Check the server terminal and `GROQ_BASE_URL`. |
| Error that tools are not supported, or the reply contains tool-call JSON as plain text | Start llama-server with `--jinja`. If it persists, use the 7B model. |
| Agent loops until `MAX_STEPS` or never writes the file | Model too small for the task. Use the 7B model, or make the goal more specific. |
| Context or token limit error | Raise `-c` (e.g. `-c 16384`), or use smaller files. |
| Very slow, or the Mac swaps | Model too big for your memory. Use a smaller model, and close other apps. |
| `401` or `403` from Hugging Face | The model is gated (e.g. Llama, Gemma). Accept its licence on huggingface.co, then create a token at huggingface.co/settings/tokens and `export HF_TOKEN=hf_...` before starting the server. |
| Results are worse than with Groq | Expected for 1.5B to 7B models. Use Lab A6 to measure exactly where the local model is good enough. |

## 7. Removing models

- llama.cpp: delete files in `~/Library/Caches/llama.cpp`
- MLX: delete the model's folder in `~/.cache/huggingface/hub`
- Ollama: `ollama rm <model>`
