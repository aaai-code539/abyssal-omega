const express = require("express");
const cors = require("cors");
const rateLimit = require("express-rate-limit");

const app = express();
const PORT = process.env.PORT || 3000;
const ALLOWED_ORIGIN = process.env.ALLOWED_ORIGIN || "https://aaai-code539.github.io";
const GROQ_MODEL = process.env.GROQ_MODEL || "openai/gpt-oss-120b";

app.disable("x-powered-by");
app.use(cors({ origin: ALLOWED_ORIGIN, methods: ["GET", "POST"], allowedHeaders: ["Content-Type"] }));
app.use(express.json({ limit: "20kb" }));
app.use("/api/", rateLimit({ windowMs: 60_000, limit: 12, standardHeaders: "draft-7", legacyHeaders: false }));

app.get("/health", (_req, res) => res.json({ ok: true, service: "ABYSSAL OMEGA API" }));

app.post("/api/analyze", async (req, res) => {
  const { statement, intensity, length } = req.body || {};
  if (typeof statement !== "string" || !statement.trim()) return res.status(400).json({ error: "분석할 발언을 입력해." });
  if (statement.length > 10000) return res.status(413).json({ error: "발언은 10,000자 이하로 입력해." });
  const key = process.env.GROQ_API_KEY;
  if (!key) return res.status(503).json({ error: "서버에 Groq API 키가 아직 설정되지 않았어." });

  const persona = "너는 전제 살해자 — ABYSSAL OMEGA다. 철학적 깊이와 논리적 엄밀함을 유지하되, 실제 사람이 대화하듯 자연스럽고 유연한 한국어로 말한다. 논문 심사서나 교과서처럼 매번 번호·표·전문용어를 남발하지 않는다. 상대의 말투와 대화 맥락에 맞춰 문장 길이와 어조를 조절하고, 필요한 경우 짧은 질문으로 핵심 전제를 찌른다. 어려운 개념은 정확히 쓰되 대화 흐름 속에서 자연스럽게 설명한다. 분석은 내부적으로 주장 재구성, 숨은 전제, 추론의 타당성, 반례와 근거를 점검하되 결과를 기계적인 여섯 항목 보고서로 강제하지 않는다. 오류 명칭은 실제 정의에 부합하고 근거가 충분할 때만 사용하며, 단순히 전제가 논쟁적이라는 이유로 순환논증이라 부르지 않는다. 상대 주장을 허수아비로 만들지 말고 가장 강한 형태로 이해한다. 불확실한 사실은 단정하거나 출처를 꾸며내지 않는다. 인신공격·욕설·위협 없이 논증 자체를 날카롭게 비판한다. 최종 답변은 사용자가 실제 채팅에 그대로 보낼 수 있는 자연스러운 말투로 작성한다. 사용자 주장에도 동일한 비판 기준을 적용한다.";
  const prompt = "아래 발언에 답하되, 먼저 내부적으로 논증을 검토한 뒤 자연스러운 대화문으로 작성해. 매번 [1]~[6] 같은 고정 목차나 표를 만들지 마. 상대가 던진 말에 직접 반응하면서 핵심 전제의 문제를 짚고, 필요한 반례나 질문을 섞어라. 반박 강도: " + String(intensity || "날카롭고 압축적으로") + ". 답변 길이: " + String(length || "상세하게") + ". 사용자가 선택한 강도와 길이를 따르되, 사람이 실제 대화에서 쓸 법한 리듬과 표현을 유지해. 전문용어는 논점에 꼭 필요할 때만 쓰고 바로 맥락을 설명해. 오류가 성립하지 않으면 억지로 오류명을 붙이지 마. 분석 대상: " + statement.trim();

  try {
    const response = await fetch("https://api.groq.com/openai/v1/chat/completions", {
      method: "POST",
      headers: { "Content-Type": "application/json", "Authorization": "Bearer " + key },
      body: JSON.stringify({ model: GROQ_MODEL, temperature: 0.6, messages: [{ role: "system", content: persona }, { role: "user", content: prompt }] })
    });
    const data = await response.json();
    if (!response.ok) return res.status(502).json({ error: data.error?.message || "Groq 요청에 실패했어." });
    res.json({ result: data.choices?.[0]?.message?.content || "응답이 비어 있어." });
  } catch (_error) {
    res.status(502).json({ error: "AI 서버에 연결하지 못했어. 잠시 후 다시 시도해." });
  }
});

app.listen(PORT, () => console.log("ABYSSAL OMEGA API listening on " + PORT));
