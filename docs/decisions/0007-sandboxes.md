# 7. Sandboxes are containers on machines of their own

**Decision.** Code from agents runs in a container without rights, without a network, with fixed limits of time, memory
and processes, and is removed after each use. In production these containers run under gVisor, on machines that hold
nothing else. Browsers and custom agents reach the outside only through our exit proxy, which knows the allowed hosts.

**Why.** Small virtual machines would be a stronger wall, but need machines with special hardware rights. gVisor puts a
second kernel in between and runs on normal ones.

**The weak spot.** The Docker inside the sandbox pods has full rights on its machine. That is why the machines are
separate, the pod has no cloud rights worth stealing, and it holds no key that opens another service. If a customer needs a
stronger wall, replace `ContainerClient`. Nothing else knows about Docker.
