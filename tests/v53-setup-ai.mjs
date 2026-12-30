// Offline tests. Never install, download, or launch Ollama.
import assert from 'node:assert/strict'
import {test} from 'node:test'
import {setup} from '../tools/setup-ai.mjs'

const model='deepseek-r1:1.5b'
const local={details:{format:'gguf'}}
const json=(item,status=200)=>new Response(JSON.stringify(item),{status})
const offline=()=>Promise.reject(new TypeError('offline',{cause:{code:'ECONNREFUSED'}}))
function fixture(steps){
  return async(url,options)=>{
    const [path,result]=steps.shift()
    assert.equal(url,'http://127.0.0.1:11434/api/'+path)
    assert.equal(options.redirect,'error')
    if(path!=='tags')assert.equal(JSON.parse(options.body).model,model)
    return result()
  }
}
const tags=['tags',()=>json({models:[]})]
const missing=['show',()=>json({},404)]
const show=['show',()=>json(local)]
const chat=['chat',()=>json({done:true,message:{content:'{"ok":true}'}})]
const noStart=()=>assert.fail('unexpected service startup')

test('check mode never starts or downloads a model',async()=>{
  await assert.rejects(setup({model,check:true,start:noStart,send:offline}),/未运行/)
  await assert.rejects(setup({model,check:true,start:noStart,send:fixture([tags,missing])}),/缺少模型/)
  await setup({model,check:true,start:noStart,send:fixture([tags,show,chat])})
})

test('first setup starts Ollama, parses streamed pull, then checks output',async()=>{
  let started=0
  const pull=['pull',()=>new Response('{"status":"downloading","total":42,"completed":42}\n{"status":"success"}')]
  const steps=[['tags',offline],tags,missing,pull,show,chat]
  await setup({model,start:async()=>started++,send:fixture(steps)})
  assert.equal(started,1)
  assert.equal(steps.length,0)
})

test('stop after failed download or invalid output',async()=>{
  const pull=['pull',()=>json({error:'missing tag'})]
  await assert.rejects(setup({model,start:noStart,send:fixture([tags,missing,pull])}),/下载失败/)
  const invalid=['chat',()=>json({done:true,message:{content:'bad'}})]
  await assert.rejects(setup({model,start:noStart,send:fixture([tags,show,invalid])}),/结构化输出验证失败/)
})

test('refuse cloud model tags, unsafe values and alias metadata before inference',async()=>{
  for(const name of ['qwen:cloud','x:1b-cloud','http://example.org/foo','x & echo']){
    await assert.rejects(setup({model:name,send:fixture([])}),/本地模型名/)
  }
  const remote=['show',()=>json({...local,remote_model:'cloud'})]
  await assert.rejects(setup({model,start:noStart,send:fixture([tags,remote])}),/完整下载/)
})
