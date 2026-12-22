import { clsx, type ClassValue } from "clsx";
import { twMerge } from "tailwind-merge";

/** Joins class names. A later one wins over an earlier one. */
export function cn(...names: ClassValue[]): string {
  return twMerge(clsx(names));
}
