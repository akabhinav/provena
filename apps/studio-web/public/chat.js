/* Provena chat. Put this line into your website:
   <script src="https://YOUR-STUDIO/chat.js" data-channel="CHANNEL-ID" async></script>
   Optional: data-color="#0b6b61" and data-label="Ask us". */
(() => {
  const script = document.currentScript;
  const channel = script?.dataset.channel;
  if (!channel || document.getElementById("provena-chat")) return;
  const color = script.dataset.color || "#0b6b61";
  const label = script.dataset.label || "Ask us";

  const place = document.createElement("div");
  place.id = "provena-chat";
  // The styles of the website cannot reach in here, and ours cannot get out.
  const root = place.attachShadow({ mode: "open" });
  const styles = new CSSStyleSheet();
  styles.replaceSync(`
    button { position: fixed; right: 20px; bottom: 20px; z-index: 2147483000; border: 0; border-radius: 999px;
      padding: 14px 20px; font: 600 15px system-ui, sans-serif; color: #fff; cursor: pointer;
      box-shadow: 0 6px 24px rgb(0 0 0 / 25%); }
    button:focus-visible { outline: 3px solid #fff; outline-offset: -5px; }
    button.open { bottom: auto; top: max(20px, calc(100dvh - 648px)); right: 28px; padding: 8px 13px;
      box-shadow: none; }
    iframe { position: fixed; right: 20px; bottom: 20px; z-index: 2147482999; width: 380px;
      height: min(640px, calc(100dvh - 40px)); border: 1px solid rgb(0 0 0 / 12%); border-radius: 14px;
      background: #fff; box-shadow: 0 12px 48px rgb(0 0 0 / 25%); }
    [hidden] { display: none; }
    @media (max-width: 480px) {
      iframe { inset: 0; width: 100%; height: 100dvh; border: 0; border-radius: 0; }
      button.open { top: 8px; right: 10px; }
    }`);
  root.adoptedStyleSheets = [styles];

  const button = document.createElement("button");
  button.style.background = color;
  const frame = document.createElement("iframe");
  frame.title = label;
  frame.hidden = true;

  const show = (isOpen) => {
    // The chat loads only when a visitor wants it, so the website stays fast.
    if (isOpen && !frame.src) frame.src = `${new URL(script.src).origin}/site-chat/${channel}`;
    frame.hidden = !isOpen;
    button.classList.toggle("open", isOpen);
    button.textContent = isOpen ? "✕" : label;
    button.setAttribute("aria-label", isOpen ? "Close the chat" : label);
    button.setAttribute("aria-expanded", String(isOpen));
  };
  button.addEventListener("click", () => show(frame.hidden));
  root.addEventListener("keydown", (event) => event.key === "Escape" && show(false));
  show(false);
  root.append(frame, button);
  document.body.append(place);
})();
