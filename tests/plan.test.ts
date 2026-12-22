import assert from "node:assert/strict";
import { test } from "node:test";
import {
  DAYS,
  BACKUP_MODELS,
  DEFAULT_MODEL,
  GeminiError,
  MAX_TEXT_LENGTH,
  OUTPUT_SCHEMA,
  geminiRequest,
  handlePlanRequest,
  readGeminiResponse,
  toPlan,
  type Deps,
  type ModelResult,
} from "../api/plan.ts";

const env: Record<string, string> = { GEMINI_API_KEY: "test-key", FIREBASE_PROJECT_ID: "test-project" };

function deps(overrides: Partial<Deps> = {}, answer: ModelResult = { kind: "ok", output: emptyWeek() }) {
  const asked: string[] = [];
  const d: Deps = {
    env,
    verifyToken: async (token, projectId) => {
      assert.equal(projectId, "test-project");
      if (token !== "good-token") throw new Error("bad token");
      return { uid: "u1", email: "Alex@Example.com", emailVerified: true };
    },
    askModel: async (text, apiKey, model) => {
      assert.equal(apiKey, "test-key");
      asked.push(`${model}: ${text}`);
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
  assert.deepEqual(asked, [`${DEFAULT_MODEL}: Mon: push-ups`]);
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

test("bad requests are turned away before Gemini is asked", async () => {
  const { d, asked } = deps();
  assert.equal((await handlePlanRequest(new Request("https://example.test/api/plan"), d)).status, 405);
  assert.equal((await handlePlanRequest(post({ text: "   " }), d)).status, 400);
  assert.equal((await handlePlanRequest(post({ words: "hi" }), d)).status, 400);
  assert.equal((await handlePlanRequest(post({ text: "x".repeat(MAX_TEXT_LENGTH + 1) }), d)).status, 413);
  const unconfigured = deps({ env: { FIREBASE_PROJECT_ID: "test-project" } }).d;
  assert.equal((await handlePlanRequest(post({ text: "x" }), unconfigured)).status, 503);
  assert.equal(asked.length, 0);
});

test("Gemini's answer comes back in the app's plan format, within the app's limits", async () => {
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
  const status = async (answer: ModelResult) => (await handlePlanRequest(post({ text: "x" }), deps({}, answer).d)).status;
  assert.equal(await status({ kind: "refused" }), 422);
  assert.equal(await status({ kind: "too_long" }), 422);
  assert.equal(await status({ kind: "unreadable" }), 502);
  assert.equal(await status({ kind: "ok", output: "not an object" }), 502);
  const failing = async (error: Error) => {
    const response = await handlePlanRequest(post({ text: "x" }), deps({ askModel: async () => { throw error; } }).d);
    return [response.status, ((await response.json()) as { error: string }).error];
  };
  assert.deepEqual(await failing(new GeminiError(0, "network down")), [502, "Couldn't reach Gemini. Try again."]);
  assert.deepEqual(await failing(new GeminiError(429, "Resource exhausted")), [503, "Gemini's free limit is used up for now. Try again later or tomorrow."]);
  assert.deepEqual(await failing(new GeminiError(400, "API key not valid. Please pass a valid API key.")), [503, "The plan builder's Gemini key isn't working. Check GEMINI_API_KEY on the server."]);
  assert.deepEqual(await failing(new GeminiError(503, "overloaded")), [503, "Gemini is busy right now. Try again in a minute."]);
  assert.deepEqual(await failing(new Error("bug")), [502, "Couldn't reach Gemini. Try again."]);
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

test("a busy model hands over to the next free one", async () => {
  const tried: string[] = [];
  const busyThenOk = deps({
    askModel: async (_text, _key, model) => {
      tried.push(model);
      if (tried.length < 2) throw new GeminiError(503, "high demand");
      return { kind: "ok", output: emptyWeek() };
    },
  }).d;
  assert.equal((await handlePlanRequest(post({ text: "x" }), busyThenOk)).status, 200);
  assert.deepEqual(tried, [DEFAULT_MODEL, BACKUP_MODELS[0]]);

  tried.length = 0;
  const allBusy = deps({ askModel: async (_t, _k, model) => { tried.push(model); throw new GeminiError(503, "high demand"); } }).d;
  assert.equal((await handlePlanRequest(post({ text: "x" }), allBusy)).status, 503);
  assert.deepEqual(tried, [DEFAULT_MODEL, ...BACKUP_MODELS]);

  tried.length = 0;
  const badKey = deps({ askModel: async (_t, _k, model) => { tried.push(model); throw new GeminiError(400, "API key not valid"); } }).d;
  assert.equal((await handlePlanRequest(post({ text: "x" }), badKey)).status, 503);
  assert.deepEqual(tried, [DEFAULT_MODEL]);
});

test("GEMINI_MODEL switches the model without a code change", async () => {
  const { d, asked } = deps({ env: { ...env, GEMINI_MODEL: " gemini-other " } });
  assert.equal((await handlePlanRequest(post({ text: "x" }), d)).status, 200);
  assert.deepEqual(asked, ["gemini-other: x"]);
});

test("Gemini's request carries the instructions, the text and the schema", () => {
  const body = geminiRequest("Mon: squats", 0);
  assert.match(body.systemInstruction.parts[0].text, /weekly plan of Ares/);
  assert.equal(body.contents[0].parts[0].text, "<plan_text>\nMon: squats\n</plan_text>");
  assert.deepEqual(body.generationConfig, { responseMimeType: "application/json", responseJsonSchema: OUTPUT_SCHEMA, maxOutputTokens: 16000 });
  assert.deepEqual(geminiRequest("x", 1).generationConfig, {
    responseFormat: { text: { mimeType: "APPLICATION_JSON", schema: OUTPUT_SCHEMA } },
    maxOutputTokens: 16000,
  });
});

test("Gemini's response is read, skipping thoughts", () => {
  const week = emptyWeek();
  const text = JSON.stringify(week);
  assert.deepEqual(
    readGeminiResponse({
      candidates: [{ finishReason: "STOP", content: { parts: [{ text: "thinking...", thought: true }, { text: text.slice(0, 20) }, { text: text.slice(20) }] } }],
    }),
    { kind: "ok", output: week },
  );
  assert.deepEqual(readGeminiResponse({ promptFeedback: { blockReason: "SAFETY" } }), { kind: "refused" });
  assert.deepEqual(readGeminiResponse({ candidates: [{ finishReason: "SAFETY" }] }), { kind: "refused" });
  assert.deepEqual(readGeminiResponse({ candidates: [{ finishReason: "MAX_TOKENS" }] }), { kind: "too_long" });
  assert.deepEqual(readGeminiResponse({ candidates: [{ finishReason: "STOP", content: { parts: [{ text: "{oops" }] } }] }), { kind: "unreadable" });
  assert.deepEqual(readGeminiResponse({}), { kind: "unreadable" });
});
