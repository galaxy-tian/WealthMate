import { spawn } from 'node:child_process'
import { existsSync } from 'node:fs'
import { join } from 'node:path'

const cwd = process.cwd()
const args = process.argv.slice(2)
const baseURL = process.env.E2E_BASE_URL || 'http://127.0.0.1:5176'
const isWindows = process.platform === 'win32'

if (args.includes('--list')) {
  process.exit(await runPlaywright(args))
}

let viteProcess = null
let startedVite = false

try {
  if (await isFrontendReady()) {
    console.log(`Frontend already available at ${baseURL}; reusing it.`)
  } else {
    viteProcess = startVite()
    startedVite = true
    await waitForFrontend()
  }

  const exitCode = await runPlaywright(args)
  process.exit(exitCode)
} finally {
  if (startedVite && viteProcess) {
    await stopProcessTree(viteProcess.pid)
  }
}

function startVite() {
  const viteBin = join(cwd, 'node_modules', 'vite', 'bin', 'vite.js')
  if (!existsSync(viteBin)) {
    console.error('Vite is not installed. Please run npm install or npm ci first.')
    process.exit(1)
  }

  const child = spawn(process.execPath, [
    viteBin,
    '--host',
    '127.0.0.1',
    '--port',
    '5176',
    '--strictPort',
  ], {
    cwd,
    env: process.env,
    stdio: ['ignore', 'pipe', 'pipe'],
  })

  child.stdout.on('data', (chunk) => process.stdout.write(`[vite] ${chunk}`))
  child.stderr.on('data', (chunk) => process.stderr.write(`[vite] ${chunk}`))
  child.on('exit', (code, signal) => {
    if (code !== null && code !== 0) {
      console.error(`Vite exited with code ${code}.`)
    } else if (signal) {
      console.error(`Vite exited with signal ${signal}.`)
    }
  })

  return child
}

async function waitForFrontend() {
  const deadline = Date.now() + 60_000
  while (Date.now() < deadline) {
    if (viteProcess?.exitCode !== null) {
      throw new Error(`Vite exited before ${baseURL} became ready.`)
    }
    if (await isFrontendReady()) return
    await delay(1000)
  }
  throw new Error(`Frontend did not become ready at ${baseURL} within 60s.`)
}

async function isFrontendReady() {
  try {
    const response = await fetch(baseURL)
    if (!response.ok) return false
    const html = await response.text()
    return html.includes('<div id="app"')
  } catch {
    return false
  }
}

function runPlaywright(playwrightArgs) {
  return new Promise((resolve) => {
    const playwrightCli = join(cwd, 'node_modules', '@playwright', 'test', 'cli.js')
    if (!existsSync(playwrightCli)) {
      console.error('Playwright is not installed. Please run npm install or npm ci first.')
      resolve(1)
      return
    }

    const child = spawn(process.execPath, [playwrightCli, 'test', ...playwrightArgs], {
      cwd,
      env: process.env,
      stdio: 'inherit',
    })
    child.on('exit', (code) => resolve(code ?? 1))
  })
}

function stopProcessTree(pid) {
  if (!pid) return Promise.resolve()
  return new Promise((resolve) => {
    if (isWindows) {
      const killer = spawn('taskkill', ['/pid', String(pid), '/t', '/f'], { stdio: 'ignore' })
      killer.on('exit', () => resolve())
      return
    }

    try {
      process.kill(pid, 'SIGTERM')
    } catch {
      // Already stopped.
    }
    resolve()
  })
}

function delay(ms) {
  return new Promise((resolve) => setTimeout(resolve, ms))
}
