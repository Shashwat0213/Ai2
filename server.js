import express from "express";
import cors from "cors";
import helmet from "helmet";
import rateLimit from "express-rate-limit";
import dotenv from "dotenv";
dotenv.config();

const app=express();
const PORT=process.env.PORT||10000;
const allowedOrigins=(process.env.FRONTEND_ORIGIN||"").split(",").map(x=>x.trim()).filter(Boolean);
app.disable("x-powered-by");
app.use(helmet({crossOriginResourcePolicy:{policy:"cross-origin"}}));
app.use(cors({origin(origin,cb){if(!origin||allowedOrigins.includes(origin))return cb(null,true);return cb(new Error("Origin not allowed by CORS"));}}));
app.use(express.json({limit:"1mb"}));
app.use("/api/",rateLimit({windowMs:60000,limit:20,standardHeaders:"draft-7",legacyHeaders:false,message:{error:"Too many requests. Try again in a minute."}}));
const PROVIDERS={
 groq:{key:()=>process.env.GROQ_API_KEY,base:"https://api.groq.com/openai/v1"},
 openrouter:{key:()=>process.env.OPENROUTER_API_KEY,base:"https://openrouter.ai/api/v1"},
 gemini:{key:()=>process.env.GEMINI_API_KEY,base:"https://generativelanguage.googleapis.com/v1beta"}
};
function configFor(p){const c=PROVIDERS[p];if(!c)throw Error("Unsupported provider");const key=c.key();if(!key)throw Error(p+" API key is not configured in Render Environment Variables");return {...c,key};}
async function result(r){const d=await r.json().catch(()=>({}));if(!r.ok)throw Error(d?.error?.message||d?.message||`Provider HTTP ${r.status}`);return d;}
app.get("/api/health",(_req,res)=>res.json({status:"ok",app:"NEXUS AI API",providers:{groq:!!process.env.GROQ_API_KEY,openrouter:!!process.env.OPENROUTER_API_KEY,gemini:!!process.env.GEMINI_API_KEY}}));
app.get("/api/models/:provider",async(req,res)=>{try{const p=req.params.provider.toLowerCase(),c=configFor(p);let url,headers={};if(p==="gemini")url=c.base+"/models?key="+encodeURIComponent(c.key);else{url=c.base+"/models";headers.Authorization="Bearer "+c.key;}const d=await result(await fetch(url,{headers}));let models;if(p==="gemini")models=(d.models||[]).filter(x=>(x.supportedGenerationMethods||[]).includes("generateContent")).map(x=>({id:(x.name||"").replace(/^models\\//,""),name:x.displayName||x.name}));else models=(d.data||[]).filter(x=>x.id).map(x=>({id:x.id,name:x.name||x.id}));res.json({models});}catch(e){res.status(400).json({error:e.message});}});
app.post("/api/chat",async(req,res)=>{try{const p=String(req.body?.provider||"").toLowerCase(),model=String(req.body?.model||""),msgs=req.body?.messages;if(!model||model.length>180)return res.status(400).json({error:"Choose a valid model"});if(!Array.isArray(msgs)||!msgs.length||msgs.length>40)return res.status(400).json({error:"Conversation must contain 1–40 messages"});const messages=msgs.map(m=>({role:m.role==="assistant"?"assistant":"user",content:String(m.content||"").slice(0,12000)}));if(messages.some(m=>!m.content.trim()))return res.status(400).json({error:"Empty messages are not allowed"});const c=configFor(p);let reply="";if(p==="gemini"){const contents=messages.map(m=>({role:m.role==="assistant"?"model":"user",parts:[{text:m.content}]}));const u=`${c.base}/models/${encodeURIComponent(model)}:generateContent?key=${encodeURIComponent(c.key)}`;const d=await result(await fetch(u,{method:"POST",headers:{"Content-Type":"application/json"},body:JSON.stringify({contents,generationConfig:{temperature:.7,maxOutputTokens:4096}})}));reply=(d.candidates?.[0]?.content?.parts||[]).map(x=>x.text||"").join("");}else{const h={Authorization:"Bearer "+c.key,"Content-Type":"application/json"};if(p==="openrouter"){h["HTTP-Referer"]=process.env.SITE_URL||"https://example.com";h["X-Title"]="NEXUS AI";}const d=await result(await fetch(c.base+"/chat/completions",{method:"POST",headers:h,body:JSON.stringify({model,messages,temperature:.7,max_tokens:4096})}));const content=d.choices?.[0]?.message?.content||"";reply=Array.isArray(content)?content.map(x=>x.text||"").join(""):content;}if(!reply)throw Error("Model returned an empty response");res.json({reply});}catch(e){res.status(400).json({error:e.message||"Request failed"});}});
app.get("/",(_req,res)=>res.json({app:"NEXUS AI API",status:"running",endpoints:["/api/health","/api/models/:provider","/api/chat"]}));
app.use((err,_req,res,_next)=>res.status(err.message?.includes("CORS")?403:500).json({error:err.message||"Internal server error"}));
app.listen(PORT,"0.0.0.0",()=>console.log("NEXUS AI backend listening on "+PORT));
