export const meta = {
  name: 'check-fix',
  description: 'Make the approved fixes of a /check review, then do its final check',
  phases: [
    { title: 'Fix', detail: 'one agent for each fix group; groups that share a file run in file order' },
    { title: 'Final check', detail: 'the diff against the sections, and the unit tests that the file names' },
  ],
}

const { root, groups = [], finalCheck } = args

if (!root || !finalCheck) {
  throw new Error('args needs root and finalCheck')
}

const MAX_GROUPS = 8
const FINDINGS_FILE = 'plans/check-findings.md'

const REPLY = {
  type: 'object',
  properties: {
    status: { type: 'string', enum: ['DONE', 'DECISION', 'FAILED'] },
    detail: {
      type: 'string',
      description: 'for DECISION and FAILED, what fix.md asks for under What you return; empty for DONE',
    },
    found: {
      type: 'integer',
      description: 'the number of Found: paragraphs in your section',
    },
  },
  required: ['status', 'detail', 'found'],
}

const FAILED_REPLY = { status: 'FAILED', found: 0 }

const run = groups.slice(0, MAX_GROUPS)
const left = groups.slice(MAX_GROUPS).map(group => group.heading)

if (left.length > 0) {
  log(`${left.length} groups wait for the next run`)
}

let hasFailed = false

async function launch(section, phase) {
  let reply

  try {
    reply = await agent(
      [
        `Working directory: ${root}. Every relative path below is relative to it.`,
        'Read .claude/skills/check/reference/fix.md and follow it.',
        `Your section is "${section.heading}" in ${FINDINGS_FILE}.`,
      ].join('\n'),
      {
        label: section.heading,
        phase,
        schema: REPLY,
        model: section.model,
        effort: section.effort,
        agentType: 'general-purpose',
      },
    )
  } catch (error) {
    reply = { ...FAILED_REPLY, detail: error.message }
  }

  return reply ?? { ...FAILED_REPLY, detail: 'the agent ended with no reply' }
}

const sharesFile = (one, other) => one.files.some(file => other.files.includes(file))

const results = new Map()

const resultOf = index => {
  if (!results.has(index)) {
    results.set(index, fixAfterEarlierGroups(index))
  }

  return results.get(index)
}

async function fixAfterEarlierGroups(index) {
  const group = run[index]
  const earlier = run.flatMap((other, i) => (i < index && sharesFile(other, group) ? [resultOf(i)] : []))
  const isBlocked = (await Promise.all(earlier)).some(result => result.status !== 'DONE')

  if (isBlocked || hasFailed) {
    return { heading: group.heading, status: 'NOT_RUN', detail: '', found: 0 }
  }

  const reply = await launch(group, 'Fix')

  if (reply.status === 'FAILED') {
    hasFailed = true
  }

  return { heading: group.heading, ...reply }
}

const fixed = await parallel(run.map((_, index) => () => resultOf(index)))
const isReadyForFinalCheck =
  left.length === 0 && fixed.every(result => result.status === 'DONE' && result.found === 0)

return {
  groups: fixed,
  left,
  finalCheck: isReadyForFinalCheck ? await launch(finalCheck, 'Final check') : null,
}
