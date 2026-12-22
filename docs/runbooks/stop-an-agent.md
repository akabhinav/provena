# Stop an agent now

**One agent.** Open it in the studio and choose **Pause**. No new run starts, running ones are stopped, and
the tool gateway refuses their next action. This works within seconds, and needs no release.

**One run.** Open the run and choose **Stop**.

**One tool for everybody in a company.** In **Tools**, disconnect the app. The key is deleted.

**Everything, because something is badly wrong.** `kubectl -n provena scale deploy/tool-gateway --replicas 0` stops all
actions in all companies of the cell. KEDA would start it again, so first pause it:
`kubectl -n provena annotate scaledobject tool-gateway autoscaling.keda.sh/paused-replicas=0`.

Afterwards, open **Company**, look at "Who did what", and make a test case from the bad run, so that it cannot happen again.
