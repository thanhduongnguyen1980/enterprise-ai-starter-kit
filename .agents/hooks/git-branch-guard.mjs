import { execFileSync } from 'node:child_process';
import fs from 'node:fs';
import os from 'node:os';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const PROTECTED_BRANCHES = new Set(['main', 'master', 'HEAD']);
const DEFAULT_WORKSPACE = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..', '..');

const writeJson = (obj) => process.stdout.write(`${JSON.stringify(obj)}\n`);

function runGit(args, cwd) {
  try {
    return execFileSync('git', args, {
      cwd,
      encoding: 'utf8',
      timeout: 2000,
      windowsHide: true,
      stdio: ['ignore', 'pipe', 'ignore'],
    }).trim();
  } catch {
    return '';
  }
}

function getGitInfo(cwd) {
  const repoRoot = runGit(['rev-parse', '--show-toplevel'], cwd);
  if (!repoRoot) return null;
  const branch =
    runGit(['symbolic-ref', '--short', 'HEAD'], repoRoot) ||
    runGit(['rev-parse', '--abbrev-ref', 'HEAD'], repoRoot);
  return branch ? { repoRoot, branch } : null;
}

function isInsideDir(targetPath, parentDir, baseDir) {
  if (!targetPath || !parentDir) return false;
  const norm = (p) => {
    const resolved = path.resolve(baseDir || DEFAULT_WORKSPACE, p);
    return process.platform === 'win32' ? resolved.toLowerCase() : resolved;
  };
  const rel = path.relative(norm(parentDir), norm(targetPath));
  return rel === '' || (!rel.startsWith('..') && !path.isAbsolute(rel));
}

function handlePreInvocation(payload) {
  if (typeof payload.invocationNum === 'number' && payload.invocationNum !== 0) {
    return writeJson({});
  }
  const gitInfo = getGitInfo(payload.cwd || payload.workspacePaths?.[0] || DEFAULT_WORKSPACE);
  if (!gitInfo) return writeJson({});

  const stateFile = payload.artifactDirectoryPath
    ? path.join(payload.artifactDirectoryPath, 'scratch', '.git-branch-guard-state.json')
    : path.join(os.tmpdir(), 'agy-git-branch-guard-state.json');
  const key = payload.conversationId || 'default';
  let state = {};
  try {
    state = JSON.parse(fs.readFileSync(stateFile, 'utf8'));
  } catch {}

  if (state[key] === gitInfo.branch) return writeJson({});

  const previous = state[key];
  state[key] = gitInfo.branch;
  try {
    fs.mkdirSync(path.dirname(stateFile), { recursive: true });
    fs.writeFileSync(stateFile, `${JSON.stringify(state, null, 2)}\n`, 'utf8');
  } catch {}

  const label = gitInfo.branch === 'HEAD' ? 'detached HEAD' : gitInfo.branch;
  const prefix = previous ? `**Git branch changed:** \`${previous}\` -> \`${label}\`` : `**Git branch:** \`${label}\``;
  const isProtected = PROTECTED_BRANCHES.has(gitInfo.branch);
  const userMarkdown = isProtected
    ? `${prefix} *(protected — file edits are blocked; switch to a \`feat/...\` or \`fix/...\` branch)*`
    : prefix;
  const systemMessage = isProtected
    ? `[git-branch-guard] Active Git branch is '${label}' (protected). Repository file edits are blocked until switched to a non-protected branch.`
    : `[git-branch-guard] Active Git branch is '${label}'.`;

  writeJson({
    injectSteps: [{ systemMessage: { systemMessage, metadata: { user_markdown: userMarkdown } } }],
    terminationBehavior: '',
  });
}

// Guards edit/write/replace tools; shell run_command writes are governed by AGENTS.md Gate 5.
function handlePreToolUse(payload) {
  const workspaceDir = payload.cwd || payload.workspacePaths?.[0] || DEFAULT_WORKSPACE;
  const args = payload.toolCall?.args || {};
  const targetPath = args.Path || args.TargetFile || '';

  if (targetPath && isInsideDir(targetPath, payload.artifactDirectoryPath, workspaceDir)) {
    return writeJson({ decision: 'allow' });
  }

  const gitInfo = getGitInfo(workspaceDir);
  if (!gitInfo) return writeJson({ decision: 'allow' });
  if (targetPath && !isInsideDir(targetPath, gitInfo.repoRoot, workspaceDir)) {
    return writeJson({ decision: 'ask', reason: `Target file is outside repository root (${gitInfo.repoRoot}).` });
  }

  if (PROTECTED_BRANCHES.has(gitInfo.branch)) {
    const label = gitInfo.branch === 'HEAD' ? 'detached HEAD' : gitInfo.branch;
    return writeJson({
      decision: 'deny',
      reason: `Blocked by git-branch-guard: current Git branch is '${label}' (protected). Switch to a feat/... or fix/... branch before editing repository files.`,
    });
  }
  writeJson({ decision: 'allow' });
}

try {
  const raw = fs.readFileSync(0, 'utf8').trim();
  const payload = raw ? JSON.parse(raw) : {};
  if (payload.hookEventName === 'PreToolUse') handlePreToolUse(payload);
  else if (payload.hookEventName === 'PreInvocation') handlePreInvocation(payload);
  else writeJson({});
} catch {
  writeJson({});
}
