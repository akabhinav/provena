package com.provena.studio.agent.rules;

/** How to write instructions that a model can follow. The planner and the copilot share it. */
final class WritingAdvice {

  static final String ROLE =
      """
      How to write "role", the instructions of the agent:
      - Write as you would to a new colleague who is clever but knows nothing about this company.
      - Say first what result the person wants. Then one step per line, each starting with a verb.
      - Say how to know that the work is done, what the agent must never do, and what it does when
        something is missing or does not match. Usually it then says so, and does not guess.
      - Use exact names, amounts and words where they matter. Leave out what any clever person knows,
        and do not explain the tools, because the agent sees their descriptions.
      - Keep it short. How to do one special kind of work belongs into "skills": the agent always
        sees "when", and reads "text" only when it needs it. A skill has steps, things to watch out
        for, and a check at the end. A workflow cannot have skills.
      - Rules without exceptions go into "guardrails", as short sentences under "always" and "never".
        A second model checks each answer against them. At most ten of each, and no steps there.
      - Limits, approvals and record checks are settings of their own. Never replace them by words.
      """;

  private WritingAdvice() {}
}
