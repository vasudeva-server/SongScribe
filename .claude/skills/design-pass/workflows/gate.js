export const meta = {
  name: 'design-pass-gate',
  description: 'Write the findings document of one gated step of a design pass, and settle it with the advisor',
  phases: [
    { title: 'Findings', detail: 'one agent reads the code and writes the document' },
    { title: 'Advisor', detail: 'a fresh advisor checks the judgments in it' },
    { title: 'Correction', detail: 'one agent brings the document to what the advisor stated' },
  ],
}

const { root, pass, step, from = 'findings' } = args

if (!root || !pass || !['1', '2', '3'].includes(step) || !['findings', 'advisor'].includes(from)) {
  throw new Error("args needs root, pass, step '1', '2' or '3', and from 'findings' or 'advisor'")
}

const ADVISOR_MODEL = 'fable'
const FINDINGS_MODELS = { 2: 'fable' }

const FINDINGS = {
  type: 'object',
  properties: {
    status: { type: 'string', enum: ['WRITTEN', 'NO_DOCUMENT', 'TOO_LARGE', 'STOPPED'] },
    itemsToCheck: { type: 'integer', description: 'the number of items that the advisor checks' },
    problem: { type: 'string', description: 'what prevents the work, when the status is STOPPED' },
  },
  required: ['status', 'itemsToCheck'],
}

const CORRECTION = {
  type: 'object',
  properties: {
    status: { type: 'string', enum: ['DONE', 'STOPPED'] },
    covers: {
      type: 'string',
      enum: ['1', '2', '3', '2 and 3'],
      description: 'the steps that the document covers',
    },
    questions: {
      type: 'integer',
      description: 'the number of questions for the user that have no Decision: line',
    },
    contradictions: {
      type: 'array',
      items: { type: 'string' },
      description: 'each item where the code contradicts the advisor, with the evidence, its file and line',
    },
    problem: { type: 'string', description: 'what prevents the work, when the status is STOPPED' },
  },
  required: ['status', 'covers', 'questions', 'contradictions'],
}

const DOCUMENT = `plans/design-pass-${pass}/findings-${step}.md`

const launch = (role, label, phase, details, options = {}) =>
  agent(
    [
      `Working directory: ${root}.`,
      `Read .claude/skills/design-pass/reference/agents.md. Your role is ${role} in it. Follow its section and What every agent reads first.`,
      `The pass is ${pass}. The step is ${step}. The findings document is ${DOCUMENT}.`,
      ...details,
    ].join('\n'),
    { label, phase, agentType: 'general-purpose', ...options },
  )

const stopped = (role, reply) => ({
  status: 'STOPPED',
  agent: role,
  problem: reply?.problem ?? 'the agent ended with no reply',
})

const askAdvisor = (label, details) =>
  launch('The advisor', label, 'Advisor', details, { model: ADVISOR_MODEL })

const correct = (label, details) =>
  launch('The correcting agent', label, 'Correction', details, { schema: CORRECTION })

const adviceDetails = advice =>
  advice ? ['The reply of the advisor:', advice] : ['The advisor is not available.']

if (from === 'findings') {
  const model = FINDINGS_MODELS[step]
  const findings = await launch('The findings agent', `Findings of step ${step}`, 'Findings', [], {
    schema: FINDINGS,
    ...(model && { model }),
  })

  if (!findings || findings.status === 'STOPPED') {
    return stopped('The findings agent', findings)
  }

  if (findings.status !== 'WRITTEN') {
    return { status: findings.status }
  }

  if (findings.itemsToCheck === 0) {
    log('The document holds no judgment for the advisor')

    const unchecked = await correct('Decision lines', [
      'The document holds no item that the advisor checks. Write the Decision: lines, and mark the Gate.',
    ])

    return outcome(unchecked)
  }
}

const advice = await askAdvisor('Advisor check', [])
let correction = await correct('Correct the document', adviceDetails(advice))

if (correction?.status === 'DONE' && correction.contradictions.length > 0) {
  const secondAdvice = await askAdvisor('Advisor, on the evidence', [
    'An advisor answered these items, and the code contradicts the answer. Give the final answer for them.',
    'The earlier reply:',
    advice ?? '',
    'The items and the evidence:',
    ...correction.contradictions,
  ])

  correction = await correct('Settle the evidence', [
    'This is the second reply of an advisor. It covers only the items that have no Decision: line.',
    ...adviceDetails(secondAdvice),
  ])
}

return outcome(correction)

function outcome(reply) {
  if (reply?.status !== 'DONE') {
    return stopped('The correcting agent', reply)
  }

  return {
    status: reply.questions > 0 ? 'QUESTIONS' : 'SETTLED',
    covers: reply.covers,
    questions: reply.questions,
  }
}
