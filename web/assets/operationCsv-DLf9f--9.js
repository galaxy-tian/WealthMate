function s(t){let e=String(t??"");return typeof t=="string"&&/^\s*[+\-=@＝＋－＠]/.test(e)&&(e="'"+e),'"'+e.replace(/"/g,'""')+'"'}function i(t,e,o){const c=[e,...o].map(r=>r.map(s).join(",")).join(`\r
`)+`\r
`,n=document.createElement("a");n.href=URL.createObjectURL(new Blob(["\uFEFF",c],{type:"text/csv;charset=utf-8"})),n.download=t+".csv",n.click(),setTimeout(()=>URL.revokeObjectURL(n.href),5e3)}export{i as o};
