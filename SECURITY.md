# Security

**Found a weakness?** Please do not describe it in a public issue. Use **Report a vulnerability** on the Security tab of
this repository. If you do not see that button, open an issue that only asks for a private contact. Give us time to fix
it before you tell others.

## What protects a company

- **Every request is signed in.** A sign-in token must come from the right server and must be made for Provena (its
  audience is `provena`). Services talk to each other with tokens that live two minutes and open one service only.
- **Each service has a key of its own**, and accepts calls only from the services that need it. A stolen key opens no more
  than that. The service that runs strangers' code has no key at all.
- **Companies stay apart in the database itself**, even if the code has a mistake. See
  [decision 4](docs/decisions/0004-the-database-keeps-companies-apart.md).
- **Agents hold no keys.** All tools go through one gateway, which checks the version, the limits, the records and the
  approval each time. It never trusts what a run says about itself.
- **Text from outside never raises the rights of an agent.** An agent that has read such text asks a person before it
  acts, unless a trusted record confirms the values. This also holds for later turns of the same conversation.
- **Addresses that customers type cannot lead into our own network**, and redirects are not followed.
- **Code of agents runs in containers** without rights, without our network, and in production behind a second kernel.

## Events from other apps

Each channel has a secret. The sender puts three headers on each event:

| Header | Value |
|---|---|
| `X-Provena-Time` | Seconds since 1970. An event older than five minutes is refused |
| `X-Event-Id` | An ID of your own. The same ID starts only one run |
| `X-Provena-Signature` | `sha256=` and the HMAC-SHA256 of `TIME.ID.BODY` in hex, with the secret as the key |

Without `X-Event-Id`, sign `TIME.BODY`. The same body then counts as the same event.

For email channels, your mail service must refuse mail with a forged sender (DMARC) before it passes the mail on.

## What we check

`make scan` looks for leaked secrets in every commit, and for known holes in all libraries and containers. GitHub does the
same for every change and once a night. New versions wait two weeks before we use them, because stolen packages are mostly
found within days. Security fixes do not wait. Images and build steps are fixed to one exact content, not only a name.

## What nobody has checked yet

No review can prove that there are no holes. An outside company has not tried to break in, and gVisor, the network rules
and the cloud account have never run for real. All of this must happen before customers' money is at stake.
[docs/not-yet.md](docs/not-yet.md) has the full list. Some Linux packages inside the containers also have known weak
points for which their makers have no fix yet. The nightly scan tells us when a fix is out.
