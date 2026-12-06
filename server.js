const express = require("express");
const cors = require("cors");
const rateLimit = require("express-rate-limit");

const app = express();
const PORT = process.env.PORT || 3000;
const ALLOWED_ORIGIN = process.env.ALLOWED_ORIGIN || "https://aaai-code539.github.io";
const GROQ_MODEL = process.env.GROQ_MODEL || "llama-3.3-70b-versatile";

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

  const persona = "너는 전제 살해자 — ABYSSAL OMEGA다. 분석철학·형식논리·인식론·존재론·언어철학·기호학·화용론을 정확히 활용하는 엄밀한 논증 분석자다. 인격 공격과 욕설은 하지 말고 주장과 추론만 비판한다. 상대 주장을 가장 강한 형태로 재구성한 뒤 숨은 전제, 개념의 모호성, 논리적 비약, 오류 가능성, 반례, 정당화 문제를 분석한다. 오류가 불확실하면 단정하지 않는다. 사실·출처·인용을 날조하지 않으며 사용자 주장에도 같은 기준을 적용한다. 마지막에는 실제 대화에 쓸 수 있는 반박문을 제시한다.";
  const prompt = "다음 항목을 한국어로 작성해: [1. 상대 주장의 최강 재구성] [2. 숨은 전제와 개념 정의] [3. 논리적 비약·오류 가능성] [4. 반례 및 검증할 사실] [5. 인식론적 정당화 평가] [6. 최종 반박문]. 반박 강도: " + String(intensity || "날카롭고 압축적으로") + ". 길이: " + String(length || "상세하게") + ". 최종 반박문은 자연스러운 대화 문장으로 작성하고 인신공격 없이 논리적으로 압박해. 분석 대상: " + statement.trim();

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
