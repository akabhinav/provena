import type { ButtonHTMLAttributes } from "react";
import { LoaderCircle } from "lucide-react";
import { cn } from "@/lib/cn";

const LOOKS = {
  main: "bg-accent text-accent-ink hover:opacity-90",
  plain: "border border-line bg-surface hover:bg-sunken",
  quiet: "text-muted hover:bg-sunken hover:text-ink",
  danger: "border border-line bg-surface text-bad hover:bg-bad-soft",
};

interface Props extends ButtonHTMLAttributes<HTMLButtonElement> {
  look?: keyof typeof LOOKS;
  isBusy?: boolean;
  small?: boolean;
}

export function Button({ look = "plain", isBusy, small, className, children, disabled, ...rest }: Props) {
  return (
    <button
      type="button"
      disabled={disabled || isBusy}
      className={cn(
        "inline-flex shrink-0 cursor-pointer items-center justify-center gap-1.5 rounded-md font-medium whitespace-nowrap transition disabled:cursor-not-allowed disabled:opacity-50",
        small ? "h-7 px-2 text-xs" : "h-9 px-3.5 text-sm",
        LOOKS[look],
        className,
      )}
      {...rest}
    >
      {isBusy && <LoaderCircle className="size-4 animate-spin" aria-hidden />}
      {children}
    </button>
  );
}
