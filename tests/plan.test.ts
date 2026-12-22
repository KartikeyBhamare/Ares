import assert from "node:assert/strict";
import { test } from "node:test";
import { DAYS, MAX_TEXT_LENGTH, OUTPUT_SCHEMA, handlePlanRequest, toPlan, type ClaudeResult, type Deps } from "../api/plan.ts";

const env = { ANTHROPIC_API_KEY: "test-key", FIREBASE_PROJECT_ID: "test-project" };

function deps(overrides: Partial<Deps> = {}, answer: ClaudeResult = { kind: "ok", output: emptyWeek() }) {
  const asked: string[] = [];
  const d: Deps = {
    env,
    verifyToken: async (token, projectId) => {
      assert.equal(projectId, "test-project");
      if (token !== "good-token") throw new Error("bad token");
      return { uid: "u1", email: "Alex@Example.com", emailVerified: true };
    },
    askClaude: async (text) => {
      asked.push(text);
      return answer;
    },
    ...overrides,
  };
  return { d, asked };
}

function emptyWeek(): Record<string, unknown> {
  return { ...Object.fromEntries(DAYS.map((day) => [day, { title: "", exercises: [] }])), notes: [] };
}

const post = (body: unknown, token: string | null = "good-token") =>
  new Request("https://example.test/api/plan", {
    method: "POST",
    headers: { "Content-Type": "application/json", ...(token ? { Authorization: `Bearer ${token}` } : {}) },
    body: JSON.stringify(body),
  });

test("only signed-in people can use it", async () => {
  const { d, asked } = deps();
  assert.equal((await handlePlanRequest(post({ text: "Mon: push-ups" }, null), d)).status, 401);
  assert.equal((await handlePlanRequest(post({ text: "Mon: push-ups" }, "forged"), d)).status, 401);
  assert.equal(asked.length, 0);
  assert.equal((await handlePlanRequest(post({ text: "Mon: push-ups" }), d)).status, 200);
  assert.deepEqual(asked, ["Mon: push-ups"]);
});

test("the email allowlist, when set, keeps other accounts out", async () => {
  const allow = (list: string) => deps({ env: { ...env, ALLOWED_EMAILS: list } }).d;
  assert.equal((await handlePlanRequest(post({ text: "x" }), allow("someone@else.com"))).status, 403);
  assert.equal((await handlePlanRequest(post({ text: "x" }), allow(" alex@example.com , b@c.d"))).status, 200);
  const unverified = deps({
    env: { ...env, ALLOWED_EMAILS: "alex@example.com" },
    verifyToken: async () => ({ uid: "u2", email: "alex@example.com", emailVerified: false }),
  }).d;
  assert.equal((await handlePlanRequest(post({ text: "x" }), unverified)).status, 403);
});

test("bad requests are turned away before Claude is asked", async () => {
  const { d, asked } = deps();
  assert.equal((await handlePlanRequest(new Request("https://example.test/api/plan"), d)).status, 405);
  assert.equal((await handlePlanRequest(post({ text: "   " }), d)).status, 400);
  assert.equal((await handlePlanRequest(post({ words: "hi" }), d)).status, 400);
  assert.equal((await handlePlanRequest(post({ text: "x".repeat(MAX_TEXT_LENGTH + 1) }), d)).status, 413);
  const unconfigured = deps({ env: { FIREBASE_PROJECT_ID: "test-project" } }).d;
  assert.equal((await handlePlanRequest(post({ text: "x" }), unconfigured)).status, 503);
  assert.equal(asked.length, 0);
});

test("Claude's answer comes back in the app's plan format, within the app's limits", async () => {
  const output = {
    ...emptyWeek(),
    monday: {
      title: " Push ",
      exercises: [
        { name: " Push-ups ", sets: 3, measure: "reps", amount: 12 },
        { name: "push-ups", sets: 1, measure: "reps", amount: 1 }, // duplicate name: dropped
        { name: "Plank", sets: 14, measure: "seconds", amount: 47 }, // sets clamped, seconds to a step of 5
        { name: "Burpees", sets: 2, measure: "reps", amount: 500 },
        { name: "  ", sets: 3, measure: "reps", amount: 10 }, // no name: dropped
      ],
    },
    tuesday: { title: "Rest", exercises: [] }, // nothing to do: left out
    notes: ["Walking 10k steps isn't something the app tracks, so I left it out.", "", "b", "c", "d"],
  };
  const response = await handlePlanRequest(post({ text: "my week" }), deps({}, { kind: "ok", output }).d);
  assert.equal(response.status, 200);
  assert.deepEqual(await response.json(), {
    plan: {
      monday: {
        title: "Push",
        exercises: [
          { name: "Push-ups", sets: 3, reps: 12 },
          { name: "Plank", sets: 10, seconds: 45 },
          { name: "Burpees", sets: 2, reps: 100 },
        ],
      },
    },
    notes: ["Walking 10k steps isn't something the app tracks, so I left it out.", "b", "c"],
  });
});

test("refusals, cut-off answers and failures become messages the app can show", async () => {
  const status = async (answer: ClaudeResult) => (await handlePlanRequest(post({ text: "x" }), deps({}, answer).d)).status;
  assert.equal(await status({ kind: "refused" }), 422);
  assert.equal(await status({ kind: "too_long" }), 422);
  assert.equal(await status({ kind: "unreadable" }), 502);
  assert.equal(await status({ kind: "ok", output: "not an object" }), 502);
  const offline = deps({ askClaude: async () => { throw new Error("network down"); } }).d;
  const response = await handlePlanRequest(post({ text: "x" }), offline);
  assert.equal(response.status, 502);
  assert.equal(((await response.json()) as { error: string }).error, "Couldn't reach Claude. Try again.");
});

test("the output schema only uses what structured outputs accept", () => {
  const visit = (node: unknown): void => {
    if (Array.isArray(node)) return node.forEach(visit);
    if (typeof node !== "object" || node === null) return;
    const schema = node as Record<string, unknown>;
    for (const banned of ["minimum", "maximum", "multipleOf", "minLength", "maxLength", "nullable"]) {
      assert.ok(!(banned in schema), `schema uses ${banned}`);
    }
    if (schema.type === "object") {
      assert.equal(schema.additionalProperties, false);
      assert.deepEqual([...(schema.required as string[])].sort(), Object.keys(schema.properties as object).sort());
    }
    Object.values(schema).forEach(visit);
  };
  visit(OUTPUT_SCHEMA);
  assert.deepEqual(toPlan(emptyWeek()), { plan: {}, notes: [] });
});
