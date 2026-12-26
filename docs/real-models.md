# Real models

Provena starts with a simulated model, which costs nothing and follows fixed scripts. A real model needs only a key.

| Provider | Key | Models |
|---|---|---|
| Sarvam AI | `SARVAM_API_KEY` | DeepSeek V4.1 Flash, unless you choose another one that Sarvam serves |
| Anthropic | `ANTHROPIC_API_KEY` | Claude Haiku, Sonnet and Opus |
| OpenAI | `OPENAI_API_KEY` | GPT-6 Luna, GPT-6.2 Sol and GPT-6.3 Astra |
| Google | `GEMINI_API_KEY` | Gemini 3.5 Flash-Lite, 3.8 Flash and 4 Carbon |
| Any service with an OpenAI-style API | `SECOND_PROVIDER_API_KEY` | The ones that you name in the settings |

With several keys, Anthropic is asked first, then OpenAI, Google, Sarvam and the last one.

The adapters for OpenAI and Google follow their documentation of December 2026 and were not tried with a real key yet.
`make check-models` does that.

## A company brings its own keys

An admin opens **Company**, then **Your own AI keys**, and adds a key for Anthropic, OpenAI, Google or Sarvam. Provena asks
one tiny question first and saves the key only if it works.

- New work (drafts, tests, help in the studio) then goes only to the company's own accounts, never to those of Provena.
- A live agent keeps the model that it was tested with. If that model is reached with the new key, it uses the key at once.
  Otherwise it moves over when you test and publish its next version.
- The provider bills the company. Provena still counts tokens and shows what they cost at list prices, so the limits work.
- The key is locked with the master key and is never shown again. Only its last four characters are visible.
- The search in documents has its own model and does not use these keys.

## Use DeepSeek through Sarvam

1. Make a key at https://indus.sarvam.ai/key-management.
2. Save it. The command asks for the key and hides it. It is kept in `deploy/local/data/secrets.env`, which is never
   committed.
   ```
   python3 tools/local.py set-key SARVAM_API_KEY
   ```
3. See that it works. This asks a few small questions, and costs a tiny amount of money.
   ```
   make check-models
   ```
4. Use it: `python3 tools/local.py restart model-gateway`, or `make up` when you run the containers.

**Agents that are already live do not change by themselves.** An agent answers only with a model that its version was
tested with. Open the agent, go to **Releases**, choose **Test the draft**, and publish the new version. New drafts, tests
and the help in the studio use the real model at once. The simulator then never stands in for it, so mistakes stay visible.

## Choose another model

Agents ask for a tier: fast, balanced or deep. Set the model of each tier before the start:

| Setting | Standard value |
|---|---|
| `SARVAM_FAST_MODEL`, `SARVAM_BALANCED_MODEL`, `SARVAM_DEEP_MODEL` | `deepseekv4.1-flash-1214` |
| `SARVAM_INPUT_PRICE`, `SARVAM_OUTPUT_PRICE` | `0.16` and `0.63`, in USD for a million tokens |
| `SARVAM_LONGEST_ANSWER` | `4096`, the most that the smallest plan allows |
| `SARVAM_REASONING_EFFORT` | `none` |

Names on 23 December 2026, with the price in INR for a million tokens in and out. Look at
https://docs.sarvam.ai/api/token-factory for today's.

| Model | Name | Price |
|---|---|---|
| DeepSeek V4.1 Flash | `deepseekv4.1-flash-1214`, `deepseekv4.1-flash-1017` | 14 / 55 |
| Sarvam 105B | `sarvam-105b` | 10 / 25 |
| GLM-5.3 Flash | `glm5.3-flash` | 13.5 / 45 |
| GLM-5.3 | `glm5.3` | 126 / 390 |
| Gemma 4 31B | `gemma4` | 35 / 90 |
| Qwen 3.8 27B | `qwen38-27b` | 18 / 230 |

The prices of DeepSeek and Sarvam 105B are starting prices until the end of 2026. The three tiers share one price, so set
the higher one if you mix models. A wrong price means wrong cost limits. DeepSeek V4 Pro and Kimi must be opened for your
company by Sarvam first.

`none` turns thinking off. DeepSeek and Sarvam 105B accept that, but some other models may not. All this comes from the
documentation of Sarvam, so run `make check-models` after every change.

## What stays simulated

The search in documents uses an embedding model of its own (`EMBEDDING_URL`, `EMBEDDING_MODEL`). It compares words until
you set a real one.

## In production

Put the key in the secret `provena-secrets` and the other settings under `model-gateway: env:` in the Helm values.
