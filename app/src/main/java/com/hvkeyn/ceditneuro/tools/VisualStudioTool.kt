package com.hvkeyn.ceditneuro.tools

import com.hvkeyn.ceditneuro.workspace.Workspace
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.util.Locale

/**
 * A phone-sized interactive explanation: isometric cutaway, step captions, controls,
 * readouts, a try-it question and an evidence drawer. It is an original, dependency-free
 * adaptation of the teaching model in Aaryan1524/Visualize (MIT); it does not embed
 * Node, Three.js, Chrome or Kokoro.
 */
class VisualStudioTool(private val workspace: Workspace) : Tool {
    override val name = "visual_studio"
    override val description =
        "Create a self-contained interactive visual explanation (a 3D-style isometric cutaway or a diagram). " +
            "The spec has engine=spatial|diagram, parts[{id,label,kind,x,y,w,h,color,detail}], flows[{from,to,label}], " +
            "steps[{title,caption,focus[],set{}}], controls[{id,label,min,max,value,step,unit}], " +
            "readouts[{label,control,base,rate,unit}], quiz{question,options,answer,why}, evidence[]. " +
            "It writes visual/<slug>.html with Prev/Next/Play, sliders, readouts, Try it, Evidence, and optional " +
            "Web Speech narration. No Node, Three.js, CDN, or external asset. This is a phone isometric lesson, not the upstream 3D CAD engine."

    override val parameters = objectSchema(
        properties = mapOf(
            "spec" to stringProp("JSON spec described above."),
            "path" to stringProp("Optional project-relative .html path; defaults to visual/<slug>.html."),
        ),
        required = listOf("spec"),
    )

    private data class Part(
        val id: String, val label: String, val kind: String,
        val x: Double, val y: Double, val w: Double, val h: Double,
        val depth: Double, val color: String, val detail: String,
    )
    private data class Flow(val from: String, val to: String, val label: String)
    private data class Step(val title: String, val caption: String, val focus: List<String>, val set: Map<String, Double>)
    private data class Control(val id: String, val label: String, val min: Double, val max: Double, val value: Double, val step: Double, val unit: String)
    private data class Readout(val label: String, val control: String, val base: Double, val rate: Double, val unit: String)
    private data class Quiz(val question: String, val options: List<String>, val answer: Int, val why: String)
    private data class Spec(
        val engine: String, val title: String, val subtitle: String,
        val parts: List<Part>, val flows: List<Flow>, val steps: List<Step>,
        val controls: List<Control>, val readouts: List<Readout>, val quiz: Quiz?, val evidence: List<String>,
    )

    override suspend fun execute(args: JsonObject): ToolResult {
        val raw = args.stringArg("spec")?.trim().orEmpty()
        if (raw.isEmpty()) return ToolResult.error("spec is required JSON.")
        val parsed = runCatching { Json.parseToJsonElement(raw).jsonObject }.getOrElse {
            return ToolResult.error("spec is not a JSON object: ${it.message}")
        }
        val spec = runCatching { parse(parsed) }.getOrElse { return ToolResult.error(it.message ?: "Invalid spec.") }
        val html = page(spec)
        val asked = args.stringArg("path")?.trim().orEmpty()
        val rel = if (asked.isNotBlank()) asked else "visual/${slug(spec.title)}.html"
        if (!rel.endsWith(".html", ignoreCase = true)) return ToolResult.error("path must end in .html.")
        val out = runCatching { workspace.resolve(rel) }.getOrElse { return ToolResult.error(it.message ?: "Bad path.") }
        out.parentFile?.mkdirs()
        out.writeText(html, Charsets.UTF_8)
        val preview = stageSvg(spec, spec.steps.firstOrNull()?.focus.orEmpty())
        return ToolResult.ok(
            "```svg\n" + preview + "\n```\n" +
                "Interactive Visual Studio: ${spec.engine}, ${spec.parts.size} parts, ${spec.steps.size} steps.\n" +
                "HTML: $rel\nOpen with open_file path=$rel. Use the sliders, Prev/Next/Play, Try it, Evidence. " +
                "It is a self-contained phone lesson; no Node/Three.js/Kokoro is installed.",
        )
    }

    private fun parse(obj: JsonObject): Spec {
        val engine = t(obj, "engine", 20).lowercase(Locale.US).ifBlank { "diagram" }
        if (engine != "spatial" && engine != "diagram") error("engine is spatial or diagram.")
        val title = t(obj, "title", 100).ifBlank { "How it works" }
        val subtitle = t(obj, "subtitle", 220)
        val parts = obj["parts"]?.jsonArray?.mapIndexed { i, el ->
            val p = el.jsonObject
            val id = t(p, "id", 40).ifBlank { "p$i" }
            Part(
                id = id,
                label = t(p, "label", 80).ifBlank { id },
                kind = t(p, "kind", 20).lowercase(Locale.US).ifBlank { "box" },
                x = d(p, "x", 80.0 + (i % 4) * 210.0), y = d(p, "y", 90.0 + (i / 4) * 150.0),
                w = d(p, "w", 150.0).coerceIn(20.0, 900.0), h = d(p, "h", 90.0).coerceIn(14.0, 500.0),
                depth = d(p, "depth", 20.0).coerceIn(0.0, 80.0),
                color = color(t(p, "color", 20)), detail = t(p, "detail", 500),
            )
        }.orEmpty()
        if (parts.size < 1) error("parts must contain at least one item.")
        if (parts.size > 16) error("At most 16 parts.")
        val ids = parts.map { it.id }.toSet()
        if (ids.size != parts.size) error("part ids must be unique.")
        val flows = obj["flows"]?.jsonArray?.mapIndexed { i, el ->
            val f = el.jsonObject
            val from = t(f, "from", 40); val to = t(f, "to", 40)
            if (from !in ids || to !in ids) error("flow ${i + 1} points at a missing part.")
            Flow(from, to, t(f, "label", 60))
        }.orEmpty()
        val controls = obj["controls"]?.jsonArray?.mapIndexed { i, el ->
            val c = el.jsonObject
            val id = t(c, "id", 40).ifBlank { "c$i" }
            val min = d(c, "min", 0.0); val max = d(c, "max", 100.0)
            if (max <= min) error("control $id needs max > min.")
            Control(id, t(c, "label", 80).ifBlank { id }, min, max, d(c, "value", (min + max) / 2).coerceIn(min, max), d(c, "step", (max - min) / 100).coerceAtLeast(0.0001), t(c, "unit", 16))
        }.orEmpty()
        if (controls.size > 5) error("At most 5 controls.")
        val controlIds = controls.map { it.id }.toSet()
        val steps = obj["steps"]?.jsonArray?.mapIndexed { i, el ->
            val s = el.jsonObject
            Step(
                title = t(s, "title", 100).ifBlank { "Step ${i + 1}" },
                caption = t(s, "caption", 900),
                focus = s["focus"]?.jsonArray?.mapNotNull { it.jsonPrimitive.contentOrNull }?.filter { it in ids }.orEmpty(),
                set = s["set"]?.jsonObject?.mapNotNull { (k, v) ->
                    if (k in controlIds) k to (v.jsonPrimitive.contentOrNull?.toDoubleOrNull() ?: return@mapNotNull null) else null
                }?.toMap().orEmpty(),
            )
        }.orEmpty()
        if (steps.isEmpty()) error("steps must contain at least one item.")
        if (steps.size > 12) error("At most 12 steps.")
        val readouts = obj["readouts"]?.jsonArray?.mapNotNull { el ->
            val r = el.jsonObject
            val control = t(r, "control", 40)
            if (control !in controlIds) return@mapNotNull null
            Readout(t(r, "label", 80).ifBlank { control }, control, d(r, "base", 0.0), d(r, "rate", 1.0), t(r, "unit", 20))
        }.orEmpty()
        val quiz = obj["quiz"]?.jsonObject?.let { q ->
            val options = q["options"]?.jsonArray?.mapNotNull { it.jsonPrimitive.contentOrNull }?.map { it.take(160) }.orEmpty()
            if (options.size < 2) null else Quiz(t(q, "question", 240), options, (q["answer"]?.jsonPrimitive?.contentOrNull?.toIntOrNull() ?: 0).coerceIn(0, options.lastIndex), t(q, "why", 500))
        }
        val evidence = obj["evidence"]?.jsonArray?.mapNotNull { it.jsonPrimitive.contentOrNull }?.map { it.take(400) }.orEmpty()
        return Spec(engine, title, subtitle, parts, flows, steps, controls, readouts, quiz, evidence)
    }

    private fun stageSvg(spec: Spec, focus: List<String>): String {
        val w = 1000; val h = 600
        val sb = StringBuilder()
        sb.append("<svg class=\"stage-svg\" viewBox=\"0 0 $w $h\" role=\"img\" aria-label=\"${esc(spec.title)}\">")
        sb.append("<defs><marker id=\"arrow\" markerWidth=\"9\" markerHeight=\"9\" refX=\"7\" refY=\"3\" orient=\"auto\"><path d=\"M0,0 L0,6 L8,3 z\" fill=\"#ffb46b\"/></marker><linearGradient id=\"shade\" x1=\"0\" y1=\"0\" x2=\"1\" y2=\"1\"><stop offset=\"0\" stop-color=\"#ffffff\" stop-opacity=\".12\"/><stop offset=\"1\" stop-color=\"#000000\" stop-opacity=\".22\"/></linearGradient></defs>")
        spec.parts.forEach { p ->
            val c = if (focus.isEmpty() || p.id in focus) " node" else " node dim"
            sb.append("<g class=\"$c\" data-id=\"${esc(p.id)}\" data-label=\"${esc(p.label)}\" data-detail=\"${esc(p.detail)}\">")
            val d = if (spec.engine == "spatial") p.depth else 0.0
            when (p.kind) {
                "circle" -> {
                    val r = p.w / 2
                    sb.append("<circle cx=\"${p.x + p.w / 2}\" cy=\"${p.y + p.h / 2}\" r=\"$r\" fill=\"${p.color}\" class=\"part\"/>")
                }
                "cylinder" -> {
                    sb.append("<rect x=\"${p.x}\" y=\"${p.y + 10}\" width=\"${p.w}\" height=\"${p.h - 10}\" rx=\"${p.w / 2}\" fill=\"${p.color}\" class=\"part\"/>")
                    sb.append("<ellipse cx=\"${p.x + p.w / 2}\" cy=\"${p.y + 10}\" rx=\"${p.w / 2}\" ry=\"$d\" fill=\"${p.color}\" class=\"part-top\"/>")
                }
                "beam" -> sb.append("<line x1=\"${p.x}\" y1=\"${p.y}\" x2=\"${p.x + p.w}\" y2=\"${p.y + p.h}\" stroke=\"${p.color}\" stroke-width=\"10\" stroke-linecap=\"round\" class=\"part\"/>")
                else -> {
                    if (d > 0) {
                        sb.append("<polygon points=\"${p.x},${p.y + d} ${p.x + d / 2},${p.y} ${p.x + p.w + d / 2},${p.y} ${p.x + p.w},${p.y + d}\" fill=\"${p.color}\" class=\"part-top\"/>")
                        sb.append("<polygon points=\"${p.x + p.w},${p.y + d} ${p.x + p.w + d / 2},${p.y} ${p.x + p.w + d / 2},${p.y + p.h} ${p.x + p.w},${p.y + p.h + d}\" fill=\"${p.color}\" class=\"part-side\"/>")
                    }
                    sb.append("<rect x=\"${p.x}\" y=\"${p.y + d}\" width=\"${p.w}\" height=\"${p.h}\" rx=\"8\" fill=\"${p.color}\" class=\"part\"/>")
                    if (d > 0) sb.append("<rect x=\"${p.x}\" y=\"${p.y + d}\" width=\"${p.w}\" height=\"${p.h}\" rx=\"8\" fill=\"url(#shade)\"/>")
                }
            }
            sb.append("<text x=\"${p.x + p.w / 2}\" y=\"${p.y + d + p.h / 2 + 5}\" text-anchor=\"middle\" class=\"part-label\">${esc(p.label)}</text></g>")
        }
        val centers = spec.parts.associate { it.id to ((it.x + it.w / 2) to (it.y + it.depth + it.h / 2)) }
        spec.flows.forEach { f ->
            val a = centers[f.from] ?: return@forEach; val b = centers[f.to] ?: return@forEach
            val mid = (a.first + b.first) / 2
            sb.append("<g class=\"flow\"><path d=\"M${a.first} ${a.second} C$mid ${a.second} $mid ${b.second} ${b.first} ${b.second}\" marker-end=\"url(#arrow)\"/>")
            if (f.label.isNotBlank()) sb.append("<text x=\"$mid\" y=\"${(a.second + b.second) / 2 - 8}\" text-anchor=\"middle\" class=\"flow-label\">${esc(f.label)}</text>")
            sb.append("</g>")
        }
        sb.append("</svg>")
        return sb.toString()
    }

    private fun page(spec: Spec): String {
        val stage = stageSvg(spec, spec.steps.first().focus)
        val controls = spec.controls.joinToString("") { c ->
            "<label class=\"control\"><span>${esc(c.label)} <b data-read=\"${esc(c.id)}\">${fmt(c.value)}</b>${esc(c.unit)}</span><input type=\"range\" data-control=\"${esc(c.id)}\" min=\"${c.min}\" max=\"${c.max}\" step=\"${c.step}\" value=\"${c.value}\"></label>"
        }
        val readouts = spec.readouts.joinToString("") { r ->
            "<div class=\"readout\"><span>${esc(r.label)}</span><b data-readout=\"${esc(r.control)}\" data-base=\"${r.base}\" data-rate=\"${r.rate}\">${fmt(r.base + r.rate * (spec.controls.firstOrNull { it.id == r.control }?.value ?: 0.0))}${esc(r.unit)}</b></div>"
        }
        val steps = spec.steps.joinToString("") { s ->
            val q = s.caption.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n")
            "<span title=\"${esc(s.title)}\">${esc(s.caption.take(80))}</span>"
        }
        val options = spec.quiz?.options?.joinToString("") { "<button class=\"option\" type=\"button\">${esc(it)}</button>" }.orEmpty()
        val evidence = spec.evidence.joinToString("") { "<li>${esc(it)}</li>" }
        return """<!doctype html>
<html lang="en" data-theme="dark">
<head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
<title>${esc(spec.title)} · Visual Studio</title>
<style>
*{box-sizing:border-box}body{margin:0;background:#0b0d11;color:#f4f0e6;font-family:-apple-system,BlinkMacSystemFont,'Segoe UI',sans-serif}
header{padding:18px 18px 10px;display:flex;gap:14px;align-items:flex-start;justify-content:space-between;border-bottom:1px solid #252b36}
.eyebrow{font:600 10px ui-monospace,monospace;letter-spacing:.18em;text-transform:uppercase;color:#ffb46b;margin-bottom:5px}h1{font:400 24px/1.15 Georgia,serif;margin:0 0 5px}.sub{font-size:12px;color:#9aa3b2;line-height:1.5;max-width:760px;margin:0}
.toolbar{display:flex;gap:7px;flex-wrap:wrap}button{font:600 12px system-ui;color:#f4f0e6;background:#171d28;border:1px solid #2c3546;border-radius:9px;padding:8px 10px;cursor:pointer}button:hover{border-color:#ffb46b}button.primary{background:#ffb46b;color:#1a1410;border-color:#ffb46b}
main{display:grid;grid-template-columns:minmax(0,1fr) 300px;gap:14px;max-width:1400px;margin:0 auto;padding:14px}
.stage{background:#11151d;border:1px solid #252b36;border-radius:16px;padding:12px;overflow:auto}.stage-svg{display:block;width:100%;height:auto;border-radius:10px;background:radial-gradient(700px 400px at 50% 40%,#1b2130,#0c1017)}
.node{cursor:pointer;transition:.2s}.node.dim{opacity:.2}.part{stroke:#0b0d11;stroke-width:1.2}.part-top{stroke:#0b0d11;stroke-width:1;opacity:.9}.part-side{opacity:.7}.part-label{font:600 14px system-ui;fill:#fff;pointer-events:none;text-shadow:0 1px 3px #000}.flow path{fill:none;stroke:#ffb46b;stroke-width:2;opacity:.8;stroke-dasharray:8 6;animation:flow 1.8s linear infinite}@keyframes flow{to{stroke-dashoffset:-28}}.flow-label{font:600 11px ui-monospace,monospace;fill:#ffb46b}
.stepbox{margin-top:12px;padding:14px;border:1px solid #252b36;border-radius:14px;background:#11151d}.step-title{font:600 16px Georgia,serif;margin:0 0 5px}.caption{font-size:13px;line-height:1.6;color:#b8c0ce;margin:0;min-height:42px}.dots{display:flex;gap:5px;margin-top:10px}.dot{width:7px;height:7px;border-radius:50%;background:#2c3546}.dot.on{background:#ffb46b}
aside{border:1px solid #252b36;border-radius:16px;background:#11151d;padding:14px;height:max-content;position:sticky;top:12px}aside h2{font:600 11px ui-monospace,monospace;letter-spacing:.12em;text-transform:uppercase;color:#9aa3b2;margin:0 0 10px}
.control{display:block;margin:0 0 12px;font-size:12px;color:#c8cfda}.control span{display:flex;justify-content:space-between;gap:8px;margin-bottom:5px}.control input{width:100%;accent-color:#ffb46b}.readout{display:flex;justify-content:space-between;gap:10px;border-top:1px solid #222a36;padding:7px 0;font:12px ui-monospace,monospace;color:#9aa3b2}.readout b{color:#ffb46b;font-size:14px}
details{margin-top:12px;border-top:1px solid #222a36;padding-top:9px;font-size:12px;color:#aeb7c5}summary{cursor:pointer;color:#ffb46b}ul{padding-left:18px;line-height:1.5}.quiz{margin-top:12px;border-top:1px solid #222a36;padding-top:9px}.option{display:block;width:100%;text-align:left;margin:4px 0}.option.ok{border-color:#7bd88f;background:#173122}.option.bad{border-color:#ff7d7d}.why{font-size:12px;color:#aeb7c5;margin-top:8px}
@media(max-width:800px){main{grid-template-columns:1fr}aside{position:static}h1{font-size:20px}}
</style></head>
<body>
<header><div><div class="eyebrow">Visual Studio · ${spec.engine}</div><h1>${esc(spec.title)}</h1><p class="sub">${esc(spec.subtitle.ifBlank { "Explore the model, then follow the steps." })}</p></div><div class="toolbar"><button id="theme">Light</button><button id="speak">Read aloud</button></div></header>
<main><section><div class="stage">$stage</div><div class="stepbox"><div class="step-title" id="stitle"></div><p class="caption" id="caption"></p><div class="dots" id="dots"></div></div></section><aside><h2>Controls</h2>$controls<div id="readouts">$readouts</div><details><summary>Evidence &amp; assumptions</summary><ul>$evidence</ul></details><div class="quiz" id="quiz"><h2>Now you try</h2><p id="qtext" style="font-size:13px;line-height:1.5;color:#c8cfda"></p><div id="options">$options</div><div class="why" id="why"></div></div><div class="toolbar" style="margin-top:12px"><button id="prev">Prev</button><button id="play" class="primary">Play</button><button id="next">Next</button></div></aside></main>
<script>
const spec=__SPEC__;
let step=0, playing=false, timer=null;
const parts=[...document.querySelectorAll('.node')], flows=[...document.querySelectorAll('.flow')];
const controls=[...document.querySelectorAll('input[data-control]')];
function fmt(v){return Math.abs(v)>=100?Math.round(v).toString():v.toFixed(1)}
function applyStep(i){
 step=Math.max(0,Math.min(spec.steps.length-1,i)); const s=spec.steps[step];
 document.getElementById('stitle').textContent=s.title||('Step '+(step+1));
 document.getElementById('caption').textContent=s.caption||'';
 const focus=s.focus||[];
 parts.forEach(p=>{p.classList.toggle('dim',focus.length>0&&!focus.includes(p.dataset.id));});
 flows.forEach((f,idx)=>{const from=spec.flows[idx]?.from,to=spec.flows[idx]?.to; f.style.opacity=(focus.length===0||focus.includes(from)||focus.includes(to))?'1':'.2';});
 if(s.set)for(const [k,v] of Object.entries(s.set)){const c=controls.find(x=>x.dataset.control===k);if(c)c.value=v;}
 updateReadouts();
 const dots=document.getElementById('dots'); dots.innerHTML=spec.steps.map((_,j)=>'<span class="dot'+(j===step?' on':'')+'"></span>').join('');
}
function updateReadouts(){
 controls.forEach(c=>{const el=document.querySelector('[data-read="'+c.dataset.control+'"]');if(el)el.textContent=fmt(+c.value);});
 document.querySelectorAll('[data-readout]').forEach(el=>{const c=controls.find(x=>x.dataset.control===el.dataset.readout);if(!c)return;el.textContent=fmt(+el.dataset.base + +el.dataset.rate*(+c.value));});
}
controls.forEach(c=>c.addEventListener('input',()=>{updateReadouts();}));
document.getElementById('prev').onclick=()=>{stop();applyStep(step-1)};
document.getElementById('next').onclick=()=>{stop();applyStep(step+1)};
document.getElementById('play').onclick=()=>{if(playing){stop();return;}playing=true;document.getElementById('play').textContent='Pause';timer=setInterval(()=>{if(step>=spec.steps.length-1){stop();return;}applyStep(step+1)},5000)};
function stop(){playing=false;clearInterval(timer);document.getElementById('play').textContent='Play'}
const theme=document.getElementById('theme');theme.onclick=()=>{const r=document.documentElement;const light=r.dataset.theme==='light';r.dataset.theme=light?'dark':'light';theme.textContent=light?'Light':'Dark';document.body.style.background=light?'#f6f5f0':'#0b0d11';document.body.style.color=light?'#172033':'#f4f0e6'};
document.getElementById('speak').onclick=()=>{if(!('speechSynthesis' in window)){alert('Speech synthesis is not available in this browser.');return;}const u=new SpeechSynthesisUtterance(document.getElementById('caption').textContent);u.lang=document.documentElement.lang||'en';speechSynthesis.cancel();speechSynthesis.speak(u);};
if(spec.quiz){document.getElementById('qtext').textContent=spec.quiz.question;const opts=[...document.querySelectorAll('.option')];opts.forEach((b,i)=>b.onclick=()=>{opts.forEach(x=>x.classList.remove('ok','bad'));b.classList.add(i===spec.quiz.answer?'ok':'bad');document.getElementById('why').textContent=(i===spec.quiz.answer?'Correct. ':'Not yet. ')+(spec.quiz.why||'');});}else{document.getElementById('quiz').style.display='none';}
parts.forEach(p=>p.onclick=()=>{const d=p.dataset.detail;if(d)document.getElementById('caption').textContent=d;});
applyStep(0);
</script>
</body></html>""".replace("__SPEC__", specJson(spec))
    }

    private fun specJson(spec: Spec): String = buildString {
        append("{")
        append("\"title\":\"").append(json(spec.title)).append("\",")
        append("\"steps\":[")
        append(spec.steps.joinToString(",") { s ->
            "{\"title\":\"" + json(s.title) + "\",\"caption\":\"" + json(s.caption) + "\",\"focus\":" +
                s.focus.joinToString(",", "[", "]") { "\"" + json(it) + "\"" } + ",\"set\":{" +
                s.set.entries.joinToString(",") { (k, v) -> "\"" + json(k) + "\":" + v } + "}}"
        })
        append("],\"flows\":[")
        append(spec.flows.joinToString(",") { "{\"from\":\"" + json(it.from) + "\",\"to\":\"" + json(it.to) + "\"}" })
        append("],\"quiz\":")
        if (spec.quiz == null) append("null") else append("{\"question\":\"" + json(spec.quiz.question) + "\",\"answer\":" + spec.quiz.answer + ",\"why\":\"" + json(spec.quiz.why) + "\"}")
        append("}")
    }

    private fun json(value: String): String = value
        .replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n").replace("\r", "\\r").replace("<", "\\u003c").replace(">", "\\u003e")

    private fun t(obj: JsonObject, key: String, max: Int): String =
        obj[key]?.jsonPrimitive?.contentOrNull?.trim()?.take(max).orEmpty()

    private fun d(obj: JsonObject, key: String, default: Double): Double =
        obj[key]?.jsonPrimitive?.contentOrNull?.toDoubleOrNull()?.takeIf { it.isFinite() } ?: default

    private fun color(raw: String): String =
        if (Regex("^#[0-9a-fA-F]{6}$").matches(raw)) raw else "#8fa3bf"

    private fun fmt(v: Double): String = if (kotlin.math.abs(v) >= 100) String.format(Locale.US, "%.0f", v) else String.format(Locale.US, "%.1f", v)
    private fun esc(v: String): String = v.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;").replace("'", "&#39;")
    private fun slug(v: String): String = v.lowercase(Locale.US).replace(Regex("[^a-z0-9]+"), "-").trim('-').ifBlank { "explain" }.take(50)
}
