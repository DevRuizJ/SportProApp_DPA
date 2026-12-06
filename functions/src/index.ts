import { GoogleGenAI } from "@google/genai";
import { initializeApp } from "firebase-admin/app";
import { FieldValue, getFirestore } from "firebase-admin/firestore";
import { HttpsError, onCall } from "firebase-functions/v2/https";
import { defineSecret, defineString } from "firebase-functions/params";
import {
  buildChroniclePrompt,
  hasMatchEnded,
  normalizeMatch,
  validateNarrative,
} from "./chronicle.js";

initializeApp();

const firestore = getFirestore();
const geminiApiKey = defineSecret("GEMINI_API_KEY");
const geminiModel = defineString("GEMINI_MODEL", { default: "gemini-4-hydrogen" });

type ChronicleAction = "generate" | "regenerate" | "saveDraft" | "approve";

interface ChronicleRequest {
  action?: unknown;
  matchId?: unknown;
  narrative?: unknown;
  technicalComment?: unknown;
}

export const manageMatchChronicle = onCall<ChronicleRequest>(
  {
    region: "us-central1",
    timeoutSeconds: 120,
    memory: "512MiB",
    maxInstances: 5,
    secrets: [geminiApiKey],
  },
  async (request) => {
    const uid = request.auth?.uid;
    if (!uid) {
      throw new HttpsError("unauthenticated", "Debes iniciar sesión para gestionar crónicas.");
    }

    const user = await firestore.collection("users").doc(uid).get();
    if (user.get("role") !== "DT") {
      throw new HttpsError("permission-denied", "Solo un Director Técnico puede gestionar crónicas.");
    }

    const { action, matchId, narrative, technicalComment } = request.data;
    if (!isAction(action) || typeof matchId !== "string" || !matchId.trim()) {
      throw new HttpsError("invalid-argument", "La acción o el identificador de partido no es válido.");
    }

    const matchDocument = await firestore.collection("matches").doc(matchId).get();
    if (!matchDocument.exists) {
      throw new HttpsError("not-found", "No se encontró el partido indicado.");
    }
    let match;
    try {
      match = normalizeMatch(matchId, matchDocument.data() ?? {});
    } catch (error) {
      throw new HttpsError("failed-precondition", errorMessage(error));
    }
    if (!hasMatchEnded(match)) {
      throw new HttpsError(
        "failed-precondition",
        "El partido debe estar finalizado y registrar inicio y fin.",
      );
    }

    const chronicleRef = firestore.collection("match_chronicles").doc(matchId);
    const currentChronicle = await chronicleRef.get();
    const now = Date.now();

    if (action === "generate" || action === "regenerate") {
      if (action === "generate" && currentChronicle.exists) {
        throw new HttpsError("already-exists", "Ya existe una crónica para este partido.");
      }
      if (
        action === "regenerate" &&
        (!currentChronicle.exists || currentChronicle.get("status") !== "PENDING_APPROVAL")
      ) {
        throw new HttpsError("failed-precondition", "Solo se puede regenerar un borrador pendiente.");
      }
      const generatedNarrative = await generateNarrative(match);
      await chronicleRef.set({
        matchId,
        homeTeamName: match.homeTeamName,
        awayTeamName: match.awayTeamName,
        homeScore: match.homeScore,
        awayScore: match.awayScore,
        matchDateMillis: match.finishedAtMillis,
        narrative: generatedNarrative,
        status: "PENDING_APPROVAL",
        createdAtMillis: now,
        technicalComment: "",
        publishedAtMillis: null,
        generatedBy: uid,
      });
      return { status: "PENDING_APPROVAL" };
    }

    if (!currentChronicle.exists || currentChronicle.get("status") !== "PENDING_APPROVAL") {
      throw new HttpsError("failed-precondition", "No existe un borrador pendiente para este partido.");
    }

    if (action === "saveDraft") {
      const cleanNarrative = validatedNarrative(narrative);
      await chronicleRef.update({
        narrative: cleanNarrative,
        technicalComment: cleanComment(technicalComment),
        updatedAtMillis: now,
      });
      return { status: "PENDING_APPROVAL" };
    }

    const cleanNarrative = validatedNarrative(narrative);
    await chronicleRef.update({
      narrative: cleanNarrative,
      technicalComment: cleanComment(technicalComment),
      status: "APPROVED",
      publishedAtMillis: now,
      approvedBy: uid,
      updatedAt: FieldValue.serverTimestamp(),
    });
    return { status: "APPROVED" };
  },
);

async function generateNarrative(
  match: ReturnType<typeof normalizeMatch>,
): Promise<string> {
  try {
    const genAI = new GoogleGenAI({ apiKey: geminiApiKey.value() });
    const response = await genAI.interactions.create({
      model: geminiModel.value(),
      input: buildChroniclePrompt(match),
      generation_config: {
        temperature: 0.3,
        max_output_tokens: 1200,
      },
      store: false,
    });
    return validateNarrative(response.output_text);
  } catch (error) {
    if (error instanceof HttpsError) throw error;
    console.error("Gemini API chronicle generation failed", error);
    throw new HttpsError("internal", "Gemini API no pudo generar la crónica. Inténtalo nuevamente.");
  }
}

function isAction(value: unknown): value is ChronicleAction {
  return value === "generate" || value === "regenerate" ||
    value === "saveDraft" || value === "approve";
}

function validatedNarrative(value: unknown): string {
  try {
    return validateNarrative(value);
  } catch (error) {
    throw new HttpsError("invalid-argument", errorMessage(error));
  }
}

function cleanComment(value: unknown): string {
  if (value === undefined || value === null) return "";
  if (typeof value !== "string" || value.length > 2000) {
    throw new HttpsError("invalid-argument", "El comentario técnico no es válido.");
  }
  return value.trim();
}

function errorMessage(error: unknown): string {
  return error instanceof Error ? error.message : "Los datos enviados no son válidos.";
}
