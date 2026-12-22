# Change a secret

| Secret | How | What happens |
|---|---|---|
| Key of a customer's app | Studio, **Tools**: disconnect and connect again | Actions fail in between |
| `ANTHROPIC_API_KEY` and other providers | Change the secret, restart `model-gateway` | Nothing |
| `INTERNAL_KEY_...` of one service | See below | Nothing |
| `AUTH_SECRET` | Change it, restart `studio-web` | Everybody signs in again |
| Signing pair | Change both, restart, then publish every live agent again | Agents that are not published again stop |
| `SECRETS_MASTER_KEY` | **Do not simply change it.** Everything that it locked becomes unreadable | Needs a program that locks everything again, which does not exist yet |

**The key of one service.** `python3 tools/local.py service-keys` prints new keys. Use only the lines of that service.

1. Add `NAME=NEW-PUBLIC-KEY` to `INTERNAL_PUBLIC_KEYS`, next to the old one, and restart all services. Both keys now work.
2. Put the new private key in `INTERNAL_KEY_...`, and restart that service.
3. Remove the old public key from the list, and restart all services. Until then a stolen key still works, so hurry.

Restart with `kubectl -n provena rollout restart deploy/NAME`.
