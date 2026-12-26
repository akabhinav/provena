# An agent in WhatsApp

People write to the number of your company, and an agent answers. You need a [Meta business account](https://business.facebook.com)
and a phone number that no WhatsApp app uses. Meta also gives every app a free test number to try it first.

## Setting it up

At Meta:

1. Open [developers.facebook.com/apps](https://developers.facebook.com/apps), create an app and choose the use case
   **Connect with customers through WhatsApp**.
2. Under **WhatsApp, API setup**, add your number, or take the test number. Copy the **phone number ID**. It is not the
   number itself.
3. Under **App settings, Basic**, copy the **app secret**.
4. In the business settings, create a system user, give it the app and the WhatsApp account, and create a token with the
   permission `whatsapp_business_messaging`. The token on the page of step 2 ends after a day, so use it only for trying.

In Provena:

5. Open the agent, then **Channels**, choose **WhatsApp** and enter the three values. To try it, enter only your own number
   under **Who may write**.
6. Copy the callback URL and the verify token from the yellow box. The callback URL must be reachable from the internet with
   `https`. In the Helm chart, the path `/v1/hooks` is already open.

Back at Meta:

7. Under **WhatsApp, Configuration**, enter both and choose **Verify and save**. Then subscribe to the field `messages`.

## What people may do

Everybody who knows the number can write, so people get as little as visitors of a website:

- They have no role. A tool that needs a role stays closed, and tools without one are open. Look at the tools and documents of
  the agent first.
- Runs show a fingerprint in place of the person. The number itself is kept only as the address for the answer.
- One person can send 10 messages in a minute, and all together 500 in 24 hours unless you change it. Messages above that are
  not lost: Meta sends them again later.
- A talk goes on for as long as less than a day lies between two messages. Then a new one begins.

## Good to know

- Meta lets a company write freely for 24 hours after the last message of a person. If a colleague approves something later than
  that, the answer cannot be delivered. Message templates, which are for that case, are not built.
- Agents read and write text. For a picture or a voice message, they say so.
- Since January 2026, Meta does not allow assistants for everything on this platform. An agent that helps with your own business,
  such as orders or support, is allowed. Read the [rules of Meta](https://business.whatsapp.com/policy) before you start.
- Tested with a practice app that follows the pages of Meta, not yet with a real number.

The code: `WhatsAppService` and `WhatsAppRules` in `services/agent-runtime`.
