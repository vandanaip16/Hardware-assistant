# hardware-assistant: ask your Linux laptop about its hardware

## Run
Needs Java 21, Maven and [Ollama](https://ollama.com).

    ollama pull qwen3:8b          # or set ASSISTANT_MODEL to another tool-calling model
    mvn clean package
    java -jar target/hardware-assistant-0.1.0.jar

Check the hardware layer alone, without a model:

    java -cp target/classes com.example.hardwareassistant.hardware.HardwareDiagnostics

Optional tools: `pciutils` (lspci) and `dmidecode`. If one is missing, the bot says so.

## Root access (RAM slots only)
Do not run the app as root. Allow exactly one read-only command instead.
Find the path with `command -v dmidecode`, then run `sudo visudo -f /etc/sudoers.d/hardware-assistant`:

    YOUR_USER ALL=(root) NOPASSWD: /usr/sbin/dmidecode -t memory

Without this rule, RAM totals still work and upgrade questions answer "needs root".

## Design
    question -> ChatClient (local LLM + chat memory) -> @Tool method
             -> HardwareInfoService -> allow-listed command or fixed file -> parser -> record

| Concern | Choice |
|---|---|
| Safety | Fixed commands, no shell, tools take no parameters, timeout, output cap, cleared environment |
| Permissions | `sudo -n` for one exact command; NEEDS_ROOT otherwise |
| Accuracy | Typed records, arithmetic in Java, explicit failure status, `[checked ...]` trace |
| Portability | Missing binaries become TOOL_MISSING; `LC_ALL=C` for stable output |
| Privacy | Local model; serial numbers are never copied into records |
| Follow-ups | Window of the last 20 messages |

## Limits
- The prompt asks the model not to guess, but cannot force it. An answer with no `[checked ...]`
  line in this or an earlier turn is unverified.
- Firmware can misreport maximum RAM and soldered memory.
- No GPU memory, temperatures or network hardware yet.
- Chat history is lost on exit.

