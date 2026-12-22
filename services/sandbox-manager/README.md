# Sandbox manager

**What does it do?** It runs code that nobody has reviewed: programs that agents write, a browser, and agents that customers
bring as containers. Each one gets a fresh container that is removed afterwards. Its exit proxy lets a browser or a custom
agent reach only the allowed hosts.

**How do I run it?** `make sandbox-images` once, then `make infra build start`. Port 8085, and 3128 for the exit proxy.

**Where do I start reading?** `ContainerRules`. Every wall around the code is one line there. Then `ExitProxy`.

**What does it depend on?** Docker. In production also gVisor. It has no database.

**What do I do when it breaks?** `docker ps --filter label=provena.sandbox=true` shows what runs now. "The sandbox could not
be started" most often means that the images are missing.
