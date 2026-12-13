# Close the adapter connection when the workflow stops

Status: implemented, device check pending.

## Summary

**Problem.** After a normal stop the adapter's transport was never closed. Logcat showed, some time later:

```
System  E  java.io.IOException: socket not created
           at android.bluetooth.BluetoothSocket.close(BluetoothSocket.java:886)
           at android.bluetooth.BluetoothSocket.finalize(BluetoothSocket.java:389)
```

plus "A resource failed to call close". ObdMetrics closes its connector in two places only: `ExecutionContext.stop`
when the stop is **not** graceful, and `ConnectionManager.reconnect` before it builds a new connector. Nothing calls
`ConnectionManager.close()`. The app stops gracefully (`graceful.stop`), so the connected `BluetoothSocket` stayed open
until the GC finalized it, and the finalizer's own `close()` failed. Until then the adapter may keep the old RFCOMM
link (not proven) - a likely cause of the quick refusals `connectWithRetry` covers.

**Scope.** App side only (`:datalogger`), every transport. ObdMetrics is unchanged.

## Behaviour changes

| Situation | Before | After |
|---|---|---|
| Workflow stops (user, service, failed first connect, any end of the task) | transport left open until GC; finalizer errors | transport closed in `onStopped`; log `Socket for the device: ... is closed.` (Classic) |
| New workflow started while an old connection is still held | old one leaked | old one closed when the new start is accepted |
| Start rejected by ObdMetrics (`REJECTED`) | - | the running connection is left alone |

## Settings / keys touched

None.

## Implementation

* `connectors/ActiveConnection.kt`: holds the connection of the last accepted start. `hold(c)` closes a previously
  held one; `release()` closes and drops it, so a second call does nothing. Close failures are reported, not thrown.
* `WorkflowOrchestrator.start()`: `activeConnection.hold(connection)` when `workflow.start` returns `STARTED`.
* `WorkflowOrchestrator` lifecycle `onStopped()`: `activeConnection.release()`. ObdMetrics calls it from the task's
  `finally`, after its worker threads have ended, so nothing reads the socket any more.
* `executeRoutine()` is untouched: it obtains a connection object but runs on the already running workflow, which
  never connects it.

## Backward compatibility

No stored data or settings. Every `AdapterConnection.close()` in the app tolerates a second call.

## Tests

`ActiveConnectionTest` (`:datalogger`, plain JUnit): release closes the held connection once; a new hold closes the
previous one; holding the same connection twice does not close it; release with nothing held is a no-op; a failing
close is reported and the connection is dropped. The orchestrator wiring (`hold` on `STARTED`, `release` in
`onStopped`) has no unit test: `WorkflowOrchestrator` builds ObdMetrics' workflow itself. It is covered by the device
check below.

## Risks and verification checklist

* Risk: a start accepted before the previous workflow's `onStopped` ran (stop and start within milliseconds) gets its
  new connection closed by that `onStopped`. Its connect then fails and the first-connect guard stops it with the
  connect error (`connect-failure-recovery.md`); the user connects again.
* [ ] Device: every stop logs `Socket for the device: ... is closed.`
* [ ] Device: no `BluetoothSocket.finalize` / "A resource failed to call close" errors after stops.
* [ ] Device: connect right after a stop succeeds on attempt 1 (no "Retrying" line).

## Out of scope

Closing the connector inside ObdMetrics (`ExecutionContext.stop` calling `ConnectionManager.close()`): it would fix
every user of the library, but is a cross-repo change. The app-side close stays harmless if it is ever done.
