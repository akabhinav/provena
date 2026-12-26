# An agent on your website

Open the agent, then **Channels**, and choose **Chat on your website**. Give the chat a title, name the websites that may
show it, and copy the code. It is one line:

```html
<script src="https://YOUR-STUDIO/chat.js" data-channel="CHANNEL-ID" async></script>
```

`data-label="Ask us"` changes the words on the button, and `data-color="#0b6b61"` its color. The chat loads only when a
visitor opens it. If your website has a content security policy, allow your studio in `script-src` and `frame-src`.

## What a visitor may do

Visitors are strangers, so they get as little as possible:

- They have no role. A tool that needs a role stays closed. Tools without one are open, so look at the tools of the agent
  before you put it on a website. The same is true for its documents: visitors can ask for all that is in them.
- They see answers only. Steps, tools, reasons and the marks of sources stay inside.
- Each browser has a long random key. We store only its fingerprint, and one visitor can never read the talk of another.
- The answer always comes whole, after all checks.
- What the agent remembers about a visitor belongs to that visitor only.

## What keeps the cost down

One visitor can send 10 messages in a minute. All visitors together can send as many messages in 24 hours as the channel
allows, 500 unless you change it. The spending limit of the company counts too.

Only the websites you name can show the chat, because browsers obey that rule. A program can still send messages without a
browser, so the daily end is what really protects you.
