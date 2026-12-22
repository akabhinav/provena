"use client";

import { useCallback, useEffect, useReducer, useRef } from "react";
import { useQueryClient } from "@tanstack/react-query";
import { applyChanges } from "./edit";
import { api, ApiError } from "@/lib/api";
import type { AgentSpec, AgentView, DesignProblem, SpecChange } from "@/lib/types";

const PAUSE_BEFORE_SAVE = 700;
const MOST_UNDO = 100;

interface State {
  spec: AgentSpec;
  revision: number;
  problems: DesignProblem[];
  past: AgentSpec[];
  future: AgentSpec[];
  saving: "saved" | "waiting" | "saving" | "conflict" | "failed";
  message?: string;
}

type Action =
  | { do: "edit"; changes: SpecChange[] }
  | { do: "undo" | "redo" | "saving" }
  | { do: "saved"; view: AgentView; sent: AgentSpec }
  | { do: "failed"; error: Error }
  | { do: "load"; view: AgentView };

function reduce(state: State, action: Action): State {
  switch (action.do) {
    case "edit": {
      const past = [...state.past, state.spec].slice(-MOST_UNDO);
      return {
        ...state,
        spec: applyChanges(state.spec, action.changes),
        past,
        future: [],
        saving: "waiting",
      };
    }
    case "undo": {
      const before = state.past.at(-1);
      if (!before) return state;
      const future = [state.spec, ...state.future];
      return { ...state, spec: before, past: state.past.slice(0, -1), future, saving: "waiting" };
    }
    case "redo": {
      const [after, ...future] = state.future;
      if (!after) return state;
      return { ...state, spec: after, past: [...state.past, state.spec], future, saving: "waiting" };
    }
    case "saving":
      return { ...state, saving: "saving" };
    case "saved": {
      // The person may have typed on while we were saving. Then their newer text stays.
      const isCurrent = action.sent === state.spec;
      const { revision, problems } = action.view;
      return { ...state, revision, problems, saving: isCurrent ? "saved" : "waiting" };
    }
    case "failed": {
      const isConflict = action.error instanceof ApiError && action.error.code === "draft_changed";
      return { ...state, saving: isConflict ? "conflict" : "failed", message: action.error.message };
    }
    case "load":
      return stateOf(action.view);
  }
}

function stateOf(view: AgentView): State {
  return {
    spec: view.draft,
    revision: view.revision,
    problems: view.problems,
    past: [],
    future: [],
    saving: "saved",
  };
}

/** Keeps the draft on the screen and saves it shortly after each change. */
export function useDraft(view: AgentView) {
  const client = useQueryClient();
  const [state, dispatch] = useReducer(reduce, view, stateOf);
  const address = `agents/${view.agentId}`;
  const save = useCallback(
    async (spec: AgentSpec, revision: number) => {
      dispatch({ do: "saving" });
      try {
        const saved = await api.put<AgentView>("studio", `${address}/draft`, { revision, spec });
        client.setQueryData(["studio", address], saved);
        dispatch({ do: "saved", view: saved, sent: spec });
      } catch (error) {
        dispatch({ do: "failed", error: error as Error });
      }
    },
    [address, client],
  );
  useEffect(() => {
    if (state.saving !== "waiting") return;
    const timer = setTimeout(() => void save(state.spec, state.revision), PAUSE_BEFORE_SAVE);
    return () => clearTimeout(timer);
  }, [state.saving, state.spec, state.revision, save]);

  const isOpen = useRef(false);
  useEffect(() => {
    isOpen.current = state.saving !== "saved";
  }, [state.saving]);
  useEffect(() => {
    const warn = (event: BeforeUnloadEvent) => isOpen.current && event.preventDefault();
    window.addEventListener("beforeunload", warn);
    return () => window.removeEventListener("beforeunload", warn);
  }, []);

  return {
    ...state,
    edit: useCallback((...changes: SpecChange[]) => dispatch({ do: "edit", changes }), []),
    set: useCallback((path: string, value: unknown) => {
      dispatch({
        do: "edit",
        changes: [value === undefined ? { kind: "remove", path } : { kind: "set", path, value }],
      });
    }, []),
    undo: () => dispatch({ do: "undo" }),
    redo: () => dispatch({ do: "redo" }),
    saveAgain: () => void save(state.spec, state.revision),
    loadTheirs: async () => dispatch({ do: "load", view: await api.get<AgentView>("studio", address) }),
  };
}

export type Draft = ReturnType<typeof useDraft>;
