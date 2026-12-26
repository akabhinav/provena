import { useRead } from "@/lib/use-api";

export interface MoneyLimit {
  perMonth: number;
  currency: string;
  warnAt: number;
}

export interface MoneyState {
  limit: MoneyLimit | null;
  spent: number;
  currency: string;
  level: "FINE" | "CLOSE" | "REACHED";
  currencies: string[];
}

export const useMoney = (isWanted = true) =>
  useRead<MoneyState>("models", "usage/money", { every: 60_000, when: isWanted });
