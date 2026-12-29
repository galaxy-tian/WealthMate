// Build a standalone SQL file from the exact list used by start.mjs. Offline only.
import { readFileSync, readdirSync, mkdirSync, writeFileSync } from 'node:fs'
import { fileURLToPath } from 'node:url'
process.chdir(fileURLToPath(new URL('../',import.meta.url)))
const code=readFileSync('start.mjs','utf8')
const line=code.match(/for\s*\(const file of \[([^\]]+)\]\)/)?.[1]
if(!line) throw Error('未找到启动器初始化顺序，请核对 start.mjs')
const base=Array.from(line.matchAll(/'([a-z0-9_]+)'/g),m=>m[1]+'.sql')
const all=readdirSync('sql').filter(x=>x.endsWith('.sql')).sort()
const later=all.filter(f=>/^(1[4-9]|[2-9][0-9])_[a-z0-9_]+\.sql$/.test(f))
const list=[...base,...later]
if(!base.length||!later.length||list.length!==all.length||new Set(list).size!==all.length||all.some(x=>!list.includes(x))) throw Error('SQL 清单与初始化顺序不匹配')
const chunks=['-- 富伴 WealthMate V5.2 联合交付版  |  MySQL 8  |  UTF-8',
'-- 只在没有 advisor_unified_v3 库的新实例上执行一次。不要使用 --force 或忽略错误。',
'-- 手工建库与 Start.cmd 的本机独立建库二选一。此文件不包含 MySQL 登录凭据。',
'SET NAMES utf8mb4;', "SET time_zone = '+08:00';"]
for (const file of list) {
 const body=new TextDecoder('utf-8',{fatal:true}).decode(readFileSync('sql/'+file))
 chunks.push('', '-- ========== '+file+' ==========', body.trimEnd())
 if(later.includes(file)) chunks.push("INSERT IGNORE INTO advisor_unified_v3.ua_release(release_id) VALUES('"+file.slice(0,-4)+"');")
}
// 在手动建库时复现 TradeCalendar 默认启动使用的样本业务日。
chunks.push('', '-- 使用当前样本的最新净值日，已有结算日优先。', 'INSERT IGNORE INTO advisor_unified_v3.wm_business_day(id,business_day) SELECT 1, MAX(nav_date) FROM advisor_unified_v3.ua_nav HAVING MAX(nav_date) IS NOT NULL;')
const target='数据库资料/WealthMate_V5_完整数据库初始化.sql'
const output=Buffer.from(chunks.join('\n')+'\n','utf8')
if (process.argv.includes('--check')) {
 if(!readFileSync(target).equals(output)) throw Error('完整 SQL 与分步脚本不一致')
} else {
 mkdirSync('数据库资料',{recursive:true})
 writeFileSync(target,output)
}
console.log('SQL 完整性通过：'+base.length+' 个基础脚本、'+later.length+' 个迁移脚本，共 '+list.length+' 个。')
