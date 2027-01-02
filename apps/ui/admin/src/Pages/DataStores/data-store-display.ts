import type {DataStoreRecord} from "../../models";
import {MIME_JSON_UTF8, MIME_OCTET_STREAM, MIME_TEXT_UTF8, MIME_YAML_UTF8, MIME_ZIP} from "../../utils/mime-types";

export function formatTimestamp(value?: string): string {
  if (!value) return "Not recorded";
  const date = new Date(value);
  return Number.isNaN(date.getTime()) ? value : date.toLocaleString();
}

export function recordType(record: DataStoreRecord): string {
  return record.labels?.["wanaku.type"] || "Unspecified";
}

export function matchesSearch(record: DataStoreRecord, query: string): boolean {
  if (!query.trim()) return true;
  const values = [record.name, record.id, record.createdBy, record.updatedBy,
    ...Object.entries(record.labels || {}).flat()];
  return values.some(value => value?.toLowerCase().includes(query.trim().toLowerCase()));
}

/** How the backend stores a record payload, and how the browser should save it. */
export interface PayloadFormat {
  encoding: "text" | "base64";
  mimeType: string;
  extension?: string;
}

// Catalogs and templates store a Base64-encoded ZIP package named after the catalog, without an extension.
const ZIP_TYPES = new Set(["catalog", "catalog.removed", "template", "template.removed"]);
const KAMELET_TYPES = new Set(["kamelet-revision", "kamelet-current"]);
// Semantic authoring records and experts store plain JSON; a Kamelet current pointer stores a bare digest.
const JSON_TYPES = new Set(["semantic-definition", "semantic-publication", "semantic-current-publication",
  "semantic-expert", "semantic-expert-initialization", "mcp-server"]);
// Experts are owned by the expert API; the backend rejects their deletion from the data store.
const EXPERT_TYPES = new Set(["semantic-expert", "semantic-expert-initialization"]);
// The backend rejects the deletion of MCP servers from the data store.
const MCP_SERVER_TYPE = "mcp-server";

const ZIP_FORMAT: PayloadFormat = {encoding: "base64", mimeType: MIME_ZIP, extension: ".zip"};
const JSON_FORMAT: PayloadFormat = {encoding: "text", mimeType: MIME_JSON_UTF8, extension: ".json"};
const YAML_FORMAT: PayloadFormat = {encoding: "text", mimeType: MIME_YAML_UTF8, extension: ".yaml"};
const TEXT_FORMAT: PayloadFormat = {encoding: "text", mimeType: MIME_TEXT_UTF8, extension: ".txt"};
const BINARY_FORMAT: PayloadFormat = {encoding: "base64", mimeType: MIME_OCTET_STREAM};

export function isProtectedRecord(record: DataStoreRecord): boolean {
  const type = record.labels?.["wanaku.type"] || "";
  return ZIP_TYPES.has(type) || KAMELET_TYPES.has(type) || EXPERT_TYPES.has(type) || type === MCP_SERVER_TYPE
    || record.labels?.["semantic.immutable"] === "true"
    || record.labels?.["kamelet.immutable"] === "true"
    || [record.name, record.id].some(value => value?.startsWith("kamelet-revision-") || value?.startsWith("kamelet-current-"));
}

/** Records without a type are plain uploads, whose Base64 payload may hold anything. */
export function payloadFormat(record: DataStoreRecord): PayloadFormat {
  const type = record.labels?.["wanaku.type"] || "";
  if (ZIP_TYPES.has(type)) return ZIP_FORMAT;
  if (JSON_TYPES.has(type)) return JSON_FORMAT;
  if (type === "kamelet-revision") return YAML_FORMAT;
  if (type === "kamelet-current") return TEXT_FORMAT;
  return BINARY_FORMAT;
}

export function decodeBase64(data: string): Uint8Array {
  return Uint8Array.from(atob(data), (character) => character.charCodeAt(0));
}

export function withExtension(filename: string, extension?: string): string {
  return extension && !filename.toLowerCase().endsWith(extension) ? `${filename}${extension}` : filename;
}
