export const meta = {
  name: 'check-review',
  description: 'Collect, diagnose and confirm the findings of a /check review',
  phases: [
    { title: 'Review', detail: 'the single reviewer, or the collectors beside the first diagnosis' },
    { title: 'Diagnose', detail: 'the final diagnosis, from the reports of the collectors' },
    { title: 'Confirm', detail: 'each item against the code, and plans/check-findings.md' },
  ],
}

const {
  root,
  runDirectory,
  checkArguments,
  fileCount,
  hasProduction,
  hasTests,
  productionBatches = 1,
  testBatches = 1,
  testsOnly = false,
  passFindings = [],
} = args

if (!root || !runDirectory || !Number.isInteger(fileCount)) {
  throw new Error('args needs root, runDirectory and fileCount')
}

const SINGLE_REVIEWER_FILE_LIMIT = 8
const MAX_BATCHES = 2
const EFFORT = 'medium'
const RULES = '.claude/skills/check/reference'
const ALL_SCOPES = testsOnly
  ? 'the production and test scopes, and the production counterparts'
  : 'the production, test and doc scopes, and the production counterparts'

if (productionBatches > MAX_BATCHES || testBatches > MAX_BATCHES) {
  throw new Error(`a collector takes at most ${MAX_BATCHES} batches`)
}

const COLLECTORS = [
  {
    name: 'Correctness & Efficiency',
    file: 'correctness',
    model: 'opus',
    rules: 'Axis 3',
    material: 'the production scope',
    prefix: 'C',
    batches: productionBatches,
    runs: hasProduction && !testsOnly,
  },
  {
    name: 'Contract Mechanics',
    file: 'contract-mechanics',
    model: 'sonnet',
    rules: 'Axis 2, rules 1 to 2 and 15 to 21',
    material: 'the production scope',
    prefix: 'M',
    batches: productionBatches,
    runs: hasProduction && !testsOnly,
  },
  {
    name: 'Test Conformance',
    file: 'test-conformance',
    model: 'opus',
    rules: 'Axis 4',
    material: 'the test scope and its production counterparts',
    prefix: 'T',
    batches: testBatches,
    runs: hasTests,
  },
]

const DIAGNOSIS = {
  name: 'Diagnosis',
  model: 'fable',
  rules: testsOnly ? 'Axis 1' : 'Axis 1, and Axis 2 rules 3 to 14',
}

const SINGLE_REVIEWER = {
  name: 'Single reviewer',
  model: 'fable',
  rules: testsOnly ? 'Axes 1 and 4' : 'Axes 1 to 4',
}

const CONFIRMING = { name: 'Confirming', model: 'opus' }

const REPORT = {
  type: 'object',
  properties: {
    status: { type: 'string', enum: ['DONE', 'FAILED'] },
    findings: { type: 'integer', description: 'the number of findings in the report file' },
    symptoms: { type: 'integer', description: 'the number of symptoms in it, or 0 for a role that writes none' },
    problem: { type: 'string', description: 'what prevents the work, when the status is FAILED' },
  },
  required: ['status', 'findings', 'symptoms'],
}

const CONFIRMATION = {
  type: 'object',
  properties: {
    status: { type: 'string', enum: ['DONE', 'FAILED'] },
    findings: { type: 'integer', description: 'the number of findings in plans/check-findings.md' },
    questions: { type: 'integer', description: 'the number of open questions in it' },
    problem: { type: 'string', description: 'what prevents the work, when the status is FAILED' },
  },
  required: ['status', 'findings', 'questions'],
}

const inRunDirectory = file => `${runDirectory}/${file}`

const lines = (...parts) => parts.filter(Boolean).join('\n')

const launch = (role, prompt, { label = role.name, phase, schema }) =>
  agent(prompt, {
    label,
    phase,
    schema,
    model: role.model,
    effort: EFFORT,
    agentType: 'general-purpose',
  })

const reviewerPrompt = ({ role, section, material, report, extra }) =>
  lines(
    `Working directory: ${root}. Every relative path below is relative to it.`,
    `Read the section What every agent reads first in ${RULES}/axes.md, and follow it.`,
    `Your role is ${role.name}. Read the section ${section} in the same file, and follow it.`,
    `You own these rules of that file, and no other: ${role.rules}.`,
    `The scope file is ${inRunDirectory('scope.md')}. Your material is ${material}.`,
    `Your report file is ${inRunDirectory(report)}.`,
    extra,
    'When something is not in the named places, say so in your report and stop there. Do not widen the search.',
  )

const failure = (name, reply) => ({
  status: 'FAILED',
  agent: name,
  problem: reply?.problem ?? 'the agent ended with no reply',
})

const isDone = reply => reply?.status === 'DONE'

async function confirm(sources, diagnosisFile) {
  const reply = await launch(
    CONFIRMING,
    lines(
      `Working directory: ${root}. Every relative path below is relative to it.`,
      `Read ${RULES}/confirm.md and do Job 1.`,
      `The run directory is ${runDirectory}. The final diagnosis is ${inRunDirectory(diagnosisFile)}.`,
      `The /check arguments are: ${checkArguments || 'none'}.`,
      `These sources ran: ${sources.join(', ')}.`,
      passFindings.length > 0 &&
        `The findings documents of the design pass, for Findings that the pass settled: ${passFindings.join(', ')}.`,
    ),
    { phase: 'Confirm', schema: CONFIRMATION },
  )

  if (!isDone(reply)) {
    return failure(CONFIRMING.name, reply)
  }

  return { status: 'DONE', sources, findings: reply.findings, questions: reply.questions }
}

const nothingFound = sources => ({ status: 'DONE', sources, findings: 0, questions: 0 })

async function reviewWithOneReviewer() {
  const report = 'diagnosis.md'
  const reply = await launch(
    SINGLE_REVIEWER,
    reviewerPrompt({
      role: SINGLE_REVIEWER,
      section: 'What the single reviewer writes',
      material: ALL_SCOPES,
      report,
    }),
    { phase: 'Review', schema: REPORT },
  )

  if (!isDone(reply)) {
    return failure(SINGLE_REVIEWER.name, reply)
  }

  const sources = [SINGLE_REVIEWER.name]
  return reply.findings === 0 ? nothingFound(sources) : confirm(sources, report)
}

const collectorRuns = COLLECTORS.filter(collector => collector.runs).flatMap(collector =>
  Array.from({ length: collector.batches }, (_, index) => {
    const isBatched = collector.batches > 1
    const batch = index + 1

    return {
      role: collector,
      label: isBatched ? `${collector.name} ${batch}` : collector.name,
      material: isBatched ? `batch ${batch} of ${collector.material}` : collector.material,
      report: isBatched ? `${collector.file}-${batch}.md` : `${collector.file}.md`,
      prefix: isBatched ? `${collector.prefix}${batch}-` : collector.prefix,
    }
  }),
)

const collect = run =>
  launch(
    run.role,
    reviewerPrompt({
      role: run.role,
      section: 'What a collector writes',
      material: run.material,
      report: run.report,
      extra: `The prefix of your item numbers is ${run.prefix}.`,
    }),
    { label: run.label, phase: 'Review', schema: REPORT },
  )

const diagnose = ({ section, report, label, phase, extra }) =>
  launch(
    DIAGNOSIS,
    reviewerPrompt({ role: DIAGNOSIS, section, material: ALL_SCOPES, report, extra }),
    { label, phase, schema: REPORT },
  )

async function reviewWithCollectors() {
  const firstReport = 'first-diagnosis.md'
  const finalReport = 'diagnosis.md'

  const [first, ...collected] = await parallel([
    () =>
      diagnose({
        section: 'What the first diagnosis holds',
        report: firstReport,
        label: 'First diagnosis',
        phase: 'Review',
        extra: 'Other agents write reports into the same directory at this time. Open none of them.',
      }),
    ...collectorRuns.map(run => () => collect(run)),
  ])

  if (!isDone(first)) {
    return failure(DIAGNOSIS.name, first)
  }

  const failed = collected.findIndex(reply => !isDone(reply))

  if (failed !== -1) {
    return failure(collectorRuns[failed].label, collected[failed])
  }

  const sources = [...new Set(collectorRuns.map(run => run.role.name)), DIAGNOSIS.name]
  const itemCount = collected.reduce((sum, reply) => sum + reply.findings + reply.symptoms, 0)

  if (itemCount === 0) {
    return first.findings === 0 ? nothingFound(sources) : confirm(sources, firstReport)
  }

  const final = await diagnose({
    section: 'What the final diagnosis holds',
    report: finalReport,
    label: 'Final diagnosis',
    phase: 'Diagnose',
    extra: lines(
      `The first diagnosis is ${inRunDirectory(firstReport)}.`,
      `The reports of the collectors are: ${collectorRuns.map(run => inRunDirectory(run.report)).join(', ')}.`,
    ),
  })

  return isDone(final) ? confirm(sources, finalReport) : failure(DIAGNOSIS.name, final)
}

return fileCount > SINGLE_REVIEWER_FILE_LIMIT ? reviewWithCollectors() : reviewWithOneReviewer()
