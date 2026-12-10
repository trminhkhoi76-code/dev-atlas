# UI design brief — deferred

The current frontend is deliberately a minimal accessible shell and not a proposed final visual design. Do not inherit the previous dashboard mockup as the design system.

Design a flexible workspace for many independent developer tools. First workflow: enter URL, choose viewport, submit capture, view PNG, optionally request AI review; include empty, loading, waiting, error and completed states. Separate navigation from module-specific layouts; job center and artifact history should be reusable. Avoid excessive dashboard metrics and decorative cards. Provide keyboard access, responsive layouts, readable density, and clear data provenance.

Next PR: propose multiple distinct design directions, review with product owner, choose tokens/components/layout, then implement. Keep backend contract and module boundaries independent of that choice.
