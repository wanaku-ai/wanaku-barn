// Copies the Camel catalog that Kaoto needs into public/camel-catalog, so that it ships
// in the plugin bundle and the plugin needs no network access (see wanaku-barn#163).
// Only the Camel Main catalog of the project's Camel version is copied.
import {cpSync, mkdirSync, readFileSync, rmSync, writeFileSync} from "node:fs";
import {dirname, resolve} from "node:path";

const root = resolve(import.meta.dirname, "..");
const source = resolve(root, "node_modules/@kaoto/camel-catalog/dist/camel-catalog");
const target = resolve(root, "public/camel-catalog");

const pom = readFileSync(resolve(root, "../../../parent/pom.xml"), "utf8");
const camelVersion = /<camel\.version>([^<]+)<\/camel\.version>/.exec(pom)?.[1];
if (!camelVersion) throw new Error("camel.version not found in parent/pom.xml");

const index = JSON.parse(readFileSync(resolve(source, "index.json"), "utf8"));
const catalog = index.definitions.find((entry: {runtime: string; version: string}) => entry.runtime === "Main" && entry.version === camelVersion);
if (!catalog) {
  throw new Error(`@kaoto/camel-catalog has no Camel Main ${camelVersion} catalog. Update @kaoto/camel-catalog.`);
}

rmSync(target, {recursive: true, force: true});
mkdirSync(target, {recursive: true});
const folders = [catalog.fileName, index.xsltCatalogs, index.starterTemplates].map((file: string) => dirname(file));
for (const folder of folders) cpSync(resolve(source, folder), resolve(target, folder), {recursive: true});
writeFileSync(resolve(target, "index.json"), JSON.stringify({...index, definitions: [catalog]}));
console.log(`Copied the ${catalog.name} catalog to public/camel-catalog`);
