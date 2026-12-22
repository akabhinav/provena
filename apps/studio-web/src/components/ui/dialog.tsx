"use client";

import type { ReactNode } from "react";
import { Dialog as Base } from "radix-ui";
import { X } from "lucide-react";

interface Props {
  title: string;
  text?: string;
  isOpen: boolean;
  onClose: () => void;
  children: ReactNode;
}

export function Dialog({ title, text, isOpen, onClose, children }: Props) {
  return (
    <Base.Root open={isOpen} onOpenChange={(open) => !open && onClose()}>
      <Base.Portal>
        <Base.Overlay className="fixed inset-0 z-40 bg-black/40" />
        <Base.Content
          aria-describedby={undefined}
          className="fixed top-1/2 left-1/2 z-50 max-h-[90dvh] w-[min(42rem,calc(100vw-2rem))] -translate-1/2 overflow-y-auto rounded-xl border border-line bg-surface p-6 shadow-xl"
        >
          <div className="mb-4 flex items-start justify-between gap-4">
            <div>
              <Base.Title className="text-lg font-semibold">{title}</Base.Title>
              {text && <p className="mt-0.5 text-muted">{text}</p>}
            </div>
            <Base.Close
              aria-label="Close"
              className="cursor-pointer rounded-md p-1 text-muted hover:bg-sunken"
            >
              <X className="size-4" />
            </Base.Close>
          </div>
          {children}
        </Base.Content>
      </Base.Portal>
    </Base.Root>
  );
}
