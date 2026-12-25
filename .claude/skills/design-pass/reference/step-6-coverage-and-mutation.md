## Step 6: Coverage and mutation

**Read `.claude/rules/contracts.md` in full before you start**, because each
unexecuted region and each surviving mutant is judged against the contract, and
the answer can amend it.

**Runs in the agent of steps 4 and 5**, as *The building agent* in `agents.md`
states. Each region it leaves alone goes into its reply with the reason, for the checking
agent to judge.

**This step runs before the review of step 7 and the suite gate of step 8**, because
it can amend a contract and its tests, and both have to see the tree those
amendments left.

### Coverage — once, scoped

`./scripts/coverage.sh unit <the target's test classes>`. Once, after step 5,
never as a target.

Of **each** unexecuted region, ask exactly one question:

> Does this correspond to a contract case that is missing, or to implementation
> the contract promises nothing about?

The first answer amends the contract and its tests, and an amendment that is a
domain promise goes on the record's *Domain promises decided* like any other.
The second leaves it alone, and the reply says why. If nothing can reach
a region at all, that is a dead-code finding against production.

**You never write a test to turn a region green.**

### Mutation — opportunistic

`./scripts/mutation-test.sh [target]`, only if a specific case is worth
investigating. A surviving mutant matters only when it breaks a contract clause.
Under contract testing a **high surviving-mutant count is the expected, healthy
state**. **Never report the percentage.**

Re-run the target's unit test classes. **Snapshot.** When the checking agent finds
no fault, the main session has steps 4 to 6 committed together.
