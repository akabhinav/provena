# Agents in a sandbox: code, browser and your own program

`make sandbox-images` builds the containers, and `make first-run` does it for you. An admin connects "Sandbox for code
and web pages" once under **Tools**. The demo data has it already.

| Type | What it may do | Example |
|---|---|---|
| Code | Run short Python programs with pandas. No network at all | Sales analyst that writes code |
| Browser | Open the sites on its list, fill in forms, click and read | Tracking page checker |
| Custom | Run a container of yours. It reaches our gateways and the sites on its list, and nothing else | Reorder planner with your own code |

A browser can press buttons, so each visit counts as a change and can need the yes of a person.

## Bring your own program

Start from `services/sandbox-manager/images/custom-example`. An agent of your own is any image, in any language, that
reads `{"input": "..."}` from standard input and prints its answer. If it ends with an error, the run fails.

It finds what it needs in its environment:

| Name | Use |
|---|---|
| `PROVENA_TOKEN` | The bearer token for both gateways. It works for this run only |
| `PROVENA_MODEL_URL` | Add `/v1/chat/completions` and use any OpenAI-style library. Models are `fast`, `balanced` and `deep` |
| `PROVENA_TOOLS_URL` | `POST /tools/NAME/invoke` with `{"key": "...", "arguments": {...}}`. The same key never does something twice |
| `HTTP_PROXY`, `HTTPS_PROXY` | The only way out. Most libraries use them without a word from you |

Put the image into a registry that is allowed (`SANDBOX_REGISTRIES`), and write its name into the design of the agent.

## Good to know

- The rights of a tool are the ones in the design, whatever the program tries. It holds no key of any app.
- The run shows the tokens and the cost of every model call that the program makes through the gateway.
- The limits of the design hold here too. When the tokens or the money are used up, the model gateway answers `402`, and
  the program can still print what it has.
- A custom agent cannot wait for a person. If a tool needs a yes, the answer is `needs_approval` and nothing happens. So
  give it tools that read, and let a workflow do the change with what it found.
- In a test, tools have no prepared answers for a custom agent. Let the input bring the data, as the example does.
- What a sandbox gives back counts as text from outside.
