// 归一化画布上的示意曲面。各层共用同一条脊线和指针位移，标注始终落在曲线上。
const W = 900, H = 690, step = 3, columns = W / step + 1
const { exp, sin, cos, PI } = Math
const bell = (x:number, center:number, spread:number) => exp(-(((x - center) / spread) ** 2))

function surface() {
  const lines: { depth:number; points:Float32Array }[] = []
  for (let row=0; row<=48; row++) {
    const depth = row/48
    const z = depth*depth*(3-2*depth)
    const points = new Float32Array(columns)
    for (let i=0; i<columns; i++) {
      const x=i*step
      const ridge = 330 + 74*bell(x,160,116) - 81*bell(x,335,94)
        - 192*bell(x,569,106) - 87*bell(x,763,131)
      const front = 588 - 44*bell(x,137,127) - 173*bell(x,528,225) - 193*bell(x,795,202)
      const fold = sin(z*PI) * (48*cos(x/87 + z*2.28) - 24*bell(x,514,115))
      points[i] = (1-z)*ridge + z*front + fold
    }
    lines.push({depth,points})
  }
  return lines
}

export function mountSurface(canvas:HTMLCanvasElement) {
  const context=canvas.getContext('2d')
  if (!context) return
  const c:CanvasRenderingContext2D=context
  const lines=surface()
  const shift=new Float32Array(columns)
  const heights=new Float32Array(columns)
  const motion=matchMedia('(prefers-reduced-motion: reduce)')
  let aspect=1
  let frame=0, previous=0, time=0
  let x=0, y=0, targetX=0, targetY=0, strength=0, active=false

  function grid() {
    c.lineWidth=.95
    c.strokeStyle='rgba(124,95,187,.17)'
    c.beginPath()
    for (let u=-400; u<840; u+=67) {
      c.moveTo(u,655)
      c.lineTo(625+(u-500)*.65,397)
    }
    for (let i=0; i<11; i++) {
      const h=400+i*13+i*i*1.4
      c.moveTo(0,h)
      c.lineTo(W,h)
    }
    c.stroke()
    c.strokeStyle='rgba(103,77,153,.54)'
    c.beginPath()
    c.moveTo(45,96); c.lineTo(45,566); c.lineTo(800,566)
    c.moveTo(41,103); c.lineTo(45,96); c.lineTo(49,103)
    c.moveTo(793,562); c.lineTo(800,566); c.lineTo(793,570)
    for (let p=136; p<566; p+=43) { c.moveTo(45,p); c.lineTo(51,p) }
    for (let p=90; p<800; p+=45) { c.moveTo(p,566); c.lineTo(p,560) }
    c.stroke()
    c.fillStyle='#8166ad'
    c.font='italic 21px Georgia, serif'
    c.save()
    c.scale(aspect,1)
    c.fillText('σ',56/aspect,102)
    c.fillText('τ',809/aspect,566)
    c.restore()
  }

  function annotate(i:number, py:number, label:string) {
    const px=i*step/aspect
    c.save()
    c.scale(aspect,1)
    c.lineWidth=1.2
    c.strokeStyle='#8a60d7'
    c.setLineDash([3,4])
    c.beginPath(); c.moveTo(px,py-12); c.lineTo(px,py-59); c.stroke()
    c.setLineDash([])
    c.fillStyle='#7147b9'
    c.font='italic 23px Georgia, serif'
    c.fillText(label,px-7,py-70)
    c.beginPath(); c.arc(px,py,10,0,2*PI)
    c.fillStyle='#fff'; c.fill(); c.stroke()
    c.fillStyle='#8958e7'
    c.beginPath(); c.arc(px,py,5,0,2*PI); c.fill()
    c.restore()
  }

  function trace() {
    c.beginPath()
    for (let i=0; i<columns; i++) c.lineTo(i*step,heights[i])
    c.stroke()
  }

  function draw() {
    c.clearRect(0,0,W,H)
    grid()
    for (let i=0; i<columns; i++) {
      const px=i*step
      shift[i]=sin(px/102-time*.61)*6 + cos(px/59+time*.43)*3
        - strength*bell(px,x,97)*26
    }
    // 远处的两列细波与主曲面错相移动。
    for (let r=0; r<24; r++) {
      for (let i=0; i<columns; i++) {
        const px=i*step
        heights[i]=222+r*5.1 + 28*sin(px/53+r*.08+time*.28) +
          19*cos(px/96-r*.18-time*.27) - 53*bell(px,734,91) + shift[i]*.62
      }
      c.lineWidth=.85
      c.strokeStyle='rgba(147,112,220,.20)'
      trace()
      c.fillStyle='rgba(132,91,207,.33)'
      for(let i=r%5;i<columns;i+=5) c.fillRect(i*step,heights[i],1.65,1.65)
    }
    // 稀疏的浮点勾勒脊线，近景的点沿纵深排列。
    let alphaHeight=0, betaHeight=0
    for (const {depth,points} of lines) {
      const wave=time*.42+depth*4
      for (let i=0; i<columns; i++) {
        const px=i*step
        const lift=5*sin(px/83+wave)
        heights[i]=points[i]+shift[i]*(1-depth*.52)+lift+
          strength*bell(px,x,134)*bell(points[i],y,72)*10
      }
      const crest=bell(depth,.105,.15)
      c.lineWidth= .9+crest*.55
      c.strokeStyle='rgba(117,67,210,'+(.37+crest*.34-depth*.15)+')'
      trace()
      c.fillStyle='rgba(113,65,203,'+(.68-depth*.14)+')'
      c.beginPath()
      const offset = (depth*108+12*sin(depth*PI)) % 15
      for(let px=offset; px<W; px+=15) {
        const i=Math.floor(px/step), fraction=px/step-i
        const py=heights[i]+(heights[i+1]-heights[i])*fraction
        const radius=.98+depth*.43+.33*sin(px*.03+depth*9+time)
        c.moveTo(px+radius,py)
        c.ellipse(px,py,radius*Math.sqrt(aspect),radius/Math.sqrt(aspect),0,0,2*PI)
      }
      c.fill()
      if (depth===0) {
        c.fillStyle='rgba(120,79,211,.52)'
        for(let i=0; i<columns; i+=2) {
          const offset=6+62*(.5+.5*cos(i*72.199))**2 + sin(i+time*.6)*5
          c.fillRect(i*step,heights[i]-offset,2,2)
          c.fillRect(i*step+3,heights[i]-offset*.3,1.6,1.6)
        }
        alphaHeight=heights[113]
        betaHeight=heights[190]
      }
    }
    for(let row=0;row<13;row++) {
      for(let i=0;i<columns;i++) {
        const px=i*step
        heights[i] = 361 + row*6.1 + 42*sin((px-153)/135+row*.052)
          + 11*cos(px/56+row*.22-time*.44) + shift[i]*.8
      }
      c.lineWidth=row===2 ? 2.5 : 1
      c.strokeStyle=row===2?'rgba(255,254,255,.84)':'rgba(130,79,224,.29)'
      trace()
      c.fillStyle='rgba(130,79,224,.68)'
      for(let i=row%4; i<columns; i+=4) c.fillRect(i*step,heights[i],1.9,1.9)
    }
    annotate(113,alphaHeight,'α')
    annotate(190,betaHeight,'β')
  }

  function animate(now:number) {
    frame=requestAnimationFrame(animate)
    if (now-previous<32) return
    const dt=Math.min(.08,(now-previous)/1000)
    previous=now
    time+=dt
    const ease=1-exp(-dt*6)
    x+=(targetX-x)*ease
    y+=(targetY-y)*ease
    strength+=((active ? 1 : 0)-strength)*ease
    draw()
  }
  function resize() {
    cancelAnimationFrame(frame)
    if (document.hidden || !canvas.clientWidth || !canvas.clientHeight) return
    const ratio=Math.min(devicePixelRatio||1,2)
    canvas.width=Math.round(canvas.clientWidth*ratio)
    canvas.height=Math.round(canvas.clientHeight*ratio)
    aspect=canvas.height*W/(canvas.width*H)
    c.setTransform(canvas.width/W,0,0,canvas.height/H,0,0)
    strength=0
    active=false
    draw()
    if (!motion.matches) frame=requestAnimationFrame(animate)
  }
  function move(e:PointerEvent) {
    if(motion.matches || e.pointerType==='touch') return
    const box=canvas.getBoundingClientRect()
    targetX=(e.clientX-box.left)*W/box.width
    targetY=(e.clientY-box.top)*H/box.height
    if (!active) { x=targetX; y=targetY }
    active=true
  }
  function leave() { active=false }
  const observer=new ResizeObserver(resize)
  observer.observe(canvas)
  canvas.addEventListener('pointermove',move)
  canvas.addEventListener('pointerleave',leave)
  motion.addEventListener('change',resize)
  document.addEventListener('visibilitychange',resize)
  resize()
  return () => {
    observer.disconnect()
    cancelAnimationFrame(frame)
    canvas.removeEventListener('pointermove',move)
    canvas.removeEventListener('pointerleave',leave)
    motion.removeEventListener('change',resize)
    document.removeEventListener('visibilitychange',resize)
  }
}
