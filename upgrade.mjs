import {createInterface} from 'node:readline/promises'
import {fileURLToPath} from 'node:url'
import {join,dirname,resolve} from 'node:path'
import {createHash} from 'node:crypto'
import {existsSync,readFileSync,mkdirSync,mkdtempSync,writeFileSync,renameSync,rmSync} from 'node:fs'
const here=dirname(fileURLToPath(import.meta.url))
const out=resolve(here,'..','WealthMate-V5.3')
const manifest='tools/files.sha256'
const digest=b=>createHash('sha256').update(b).digest('hex')
async function main(){
 let src=process.argv[2]
 if(!src){
  const io=createInterface({input:process.stdin,output:process.stdout})
  try{src=await io.question('请粘贴原 V5.2 的项目根目录路径（含 Start.cmd），按回车继续：')}finally{io.close()}
 }
 src=src.trim().replace(/^["']|["']$/g,'')
 if(!src||!['Start.cmd','tools/demo52.mjs','source','lib'].every(p=>existsSync(join(src,p))))throw Error('请选择已解压的 V5.2 项目根目录。')
 if(existsSync(out))throw Error('下列目录已存在，请换一个空位置解压更新包再运行。请保留已有的数据。\n'+out)
 const payload=join(here,'payload')
 const bytes=readFileSync(join(payload,manifest))
 if(digest(bytes)!=='9f83b2db3bd648907271a5bb79c8dccebcac3005f1a414107bb61c4e64faf5ae')throw Error('更新清单损坏，请重新解压增量包。')
 const temp=mkdtempSync(join(dirname(out),'.wm-stage-'))
 let added=0, reused=0
 try{
  console.log('正在校验并生成独立目录。不会改写原目录，也不会复制登录信息和数据库。')
  for(const row of bytes.toString('utf8').trimEnd().split(/\r?\n/)){
   const path=row.slice(66)
   if(!path||/[:\\]|(^|\/)\.\.(\/|$)|^\/|^runtime\//i.test(path))throw Error('清单路径无效')
   const changed=existsSync(join(payload,path))
   const from=join(changed?payload:src,path)
   if(!existsSync(from)||digest(readFileSync(from))!==row.slice(0,64))throw Error('文件缺失或内容不一致：'+path+'\n请使用原始 V5.2 联合交付版和完整解压的增量包。')
   const dest=join(temp,path)
   mkdirSync(dirname(dest),{recursive:true})
   writeFileSync(dest,readFileSync(from),{flag:'wx'})
   if(digest(readFileSync(dest))!==row.slice(0,64))throw Error('写入校验未通过：'+path)
   if(changed)added++;else reused++
  }
  writeFileSync(join(temp,manifest),bytes,{flag:'wx'})
  if(existsSync(out))throw Error('目标已存在，请更换目录。')
  renameSync(temp,out)
 }catch(e){rmSync(temp,{recursive:true,force:true});throw e}
 console.log('完成。更新 '+added+' 个文件，复用 '+reused+' 个文件，另写入 1 份校验清单。\n'+out+'\n如需沿用旧数据库，请先阅读更新说明；新体验可直接打开新目录中的「一键体验.cmd」。')
}
main().catch(e=>{console.error('未生成新项目。'+e.message);process.exitCode=1})
