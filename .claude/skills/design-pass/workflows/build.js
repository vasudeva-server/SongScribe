export const meta = {
  name: 'design-pass-build',
  description: 'Build one or more steps of a design pass, and check that the diff is that work',
  phases: [
    { title: 'Build', detail: 'one agent at a time; a fresh one goes on where one stops' },
    { title: 'Check', detail: 'a fresh agent checks the diff, the documents and the record' },
  ],
}

const { root, pass, steps, from = 'build', corrections = [] } = args

if (!root || !pass || !steps || !['build', 'check'].includes(from)) {
  throw new Error("args needs root, pass, steps, and from 'build' or 'check'")
}

const MAX_BUILDERS = 6
const MAX_CHECKS = 2

const BUILD = {
  type: 'object',
  properties: {
    status: { type: 'string', enum: ['DONE', 'UNFINISHED', 'SPLIT', 'STOPPED'] },
    newPass: { type: 'string', description: 'the row that the pass goes on as, when the status is SPLIT' },
    questions: {
      type: 'array',
      items: { type: 'string' },
      description: 'each question that you cannot settle, complete in itself',
    },
    leftAlone: {
      type: 'array',
      items: { type: 'string' },
      description: 'each thing that you left alone although a rule could ask for it, with the reason',
    },
    problem: { type: 'string', description: 'what prevents the work, when the status is STOPPED' },
  },
  required: ['status', 'questions', 'leftAlone'],
}

const CHECK = {
  type: 'object',
  properties: {
    status: { type: 'string', enum: ['CLEAN', 'FAULTS', 'STOPPED'] },
    faults: {
      type: 'array',
      items: { type: 'string' },
      description: 'each fault: the place, what is wrong, and what is right',
    },
    problem: { type: 'string', description: 'what prevents the work, when the status is STOPPED' },
  },
  required: ['status', 'faults'],
}

const list = (title, items) => (items.length > 0 ? [title, ...items.map(item => `- ${item}`)] : [])

const launch = (role, label, phase, currentPass, details, schema) =>
  agent(
    [
      `Working directory: ${root}.`,
      `Read .claude/skills/design-pass/reference/agents.md. Your role is ${role} in it. Follow its section and What every agent reads first.`,
      `The pass is ${currentPass}. The work is step ${steps}.`,
      ...details,
    ].join('\n'),
    { label, phase, schema, agentType: 'general-purpose' },
  )

const stopped = (role, reply) => ({
  status: 'STOPPED',
  agent: role,
  problem: reply?.problem ?? 'the agent ended with no reply',
})

let currentPass = pass
let isSplit = false
let builders = 0
const leftAlone = []

async function build(toCorrect) {
  while (builders < MAX_BUILDERS) {
    builders += 1

    const reply = await launch(
      'The building agent',
      `Build step ${steps}, agent ${builders}`,
      'Build',
      currentPass,
      list('Corrections:', toCorrect),
      BUILD,
    )

    if (!reply || reply.status === 'STOPPED') {
      return stopped('The building agent', reply)
    }

    leftAlone.push(...reply.leftAlone)

    if (reply.status === 'SPLIT') {
      if (!reply.newPass) {
        return stopped('The building agent', { problem: 'the split names no row to go on as' })
      }

      currentPass = reply.newPass
      isSplit = true
    }

    if (reply.questions.length > 0) {
      return { status: 'QUESTIONS', pass: currentPass, questions: reply.questions }
    }

    if (reply.status !== 'UNFINISHED') {
      return null
    }
  }

  return { status: 'UNFINISHED', pass: currentPass }
}

let toCorrect = corrections

if (from === 'build') {
  const interruption = await build(toCorrect)

  if (interruption) {
    return interruption
  }
}

for (let check = 1; ; check += 1) {
  const reply = await launch(
    'The checking agent',
    `Check step ${steps}, round ${check}`,
    'Check',
    currentPass,
    [
      ...(isSplit ? [`Step 1 split the row ${pass}, and the pass goes on as ${currentPass}.`] : []),
      ...list('The building agent left these alone:', leftAlone),
      ...list('Corrections that were asked for:', toCorrect),
    ],
    CHECK,
  )

  if (!reply || reply.status === 'STOPPED') {
    return stopped('The checking agent', reply)
  }

  if (reply.status === 'CLEAN') {
    return { status: isSplit ? 'SPLIT' : 'DONE', pass: currentPass }
  }

  if (check === MAX_CHECKS) {
    return { status: 'FAULTS', pass: currentPass, faults: reply.faults }
  }

  toCorrect = reply.faults

  const interruption = await build(toCorrect)

  if (interruption) {
    return interruption
  }
}
