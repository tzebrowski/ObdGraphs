# Connect failure recovery (Bluetooth Classic retry, no endless "Connecting")

Status: implemented, device check pending.

## Summary

**Problem.** Every so often, AA showed its spinner forever and the phone's connection overlay
ended with a timeout. The logcat showed the RFCOMM connect to the adapter (vLinker MS) refused
44 ms after it started:

```
Failed while executing onConnecting java.io.IOException: read failed, socket might closed or timeout, read ret: -1
    at BluetoothSocket.connect ... BluetoothClassicConnection.connectToDevice
```

ObdMetrics' `Lifecycle.onConnecting` only logs what `AdapterConnection.connect()` throws. The
connector stays `null` and `CommandLoop` waits for it forever, so the app's workflow status stays
`Connecting`. Nothing was broadcast, so no screen learned about the failure.

**Scope.** Retry a quickly refused Bluetooth Classic connect, and stop the workflow when the first
connect fails on any transport. ObdMetrics is unchanged.

## Behaviour changes

| Situation | Before | After |
|---|---|---|
| Classic connect refused within ms (adapter still releasing its previous link) | Hang: AA spins, phone overlay times out after 10 s | Up to 3 attempts, 1 s apart; usually connects |
| Classic connect fails on every attempt, or a page timeout (adapter off / out of range, ≥ 4 s) | Hang | "Connect error" toast, workflow stopped (AA leaves the spinner, overlay closes) |
| Adapter not bonded any more | Silent: null streams, hang | Same as a failed connect |
| BLE / Wi-Fi / USB first connect fails | Hang (BLE toasted, but stayed Connecting) | Workflow stopped |
| Connect failure during ObdMetrics' reconnect in a running session | ObdMetrics error policy | Unchanged; Classic shows no "connect error" toast for it |

## Settings / keys touched

None.

## Implementation

- `connectors/ConnectRetry.kt`:
  - `connectWithRetry`: retries only `IOException`s that failed within `CONNECT_SLOW_FAILURE_MS`
    (4 s), at most `CONNECT_ATTEMPTS` (3) times with `CONNECT_RETRY_DELAY_MS` (1 s) between them.
    A page timeout is not retried, because each retry would add the same wait again.
  - `FirstConnectFailureGuard`: wraps the `AdapterConnection`, reports the first `connect()`
    failure and rethrows it. Later `connect()` calls are ObdMetrics' reconnects
    (`Connector.create`), which its error policy handles.
- `BluetoothClassicConnection`: a new socket for each attempt, with the failed one closed. It
  throws when the device is not bonded or the socket is not connected. Only the first `connect()`
  broadcasts `DATA_LOGGER_ERROR_CONNECT_EVENT`, as `BleConnection` already did. Later calls are
  ObdMetrics' reconnects (`Connector.create`), and a toast for each of them would repeat up to
  the configured number of reconnects.
- `WorkflowOrchestrator.start`: wraps the connection in the guard. `onConnectFailed` stops the
  logger through the service (`withDataLogger { stop() }`), the same path as a user's stop.
  ObdMetrics' `stop` cancels the workflow task, and its `finally` calls `onStopped`, which sets
  the status to `Disconnected` and broadcasts `DATA_LOGGER_STOPPED_EVENT` and the overlay unlock.

## Backward compatibility

Nothing is stored. Routines (`executeRoutine`) are not wrapped and behave as before.

## Tests

`ConnectRetryTest` (`:datalogger`):
- a success is not retried;
- a quick refusal is retried, with a pause between attempts;
- the last failure is thrown once all attempts are used;
- a page timeout is not retried;
- a non-IO error is not retried;
- the guard reports a failed first connect and rethrows it;
- the guard does not report a failed reconnect;
- the guard delegates streams, reconnect and close.

`BluetoothClassicConnectionTest` (`:datalogger`):
- a failed first connect broadcasts the connect error;
- failed reconnects do not repeat it. This test fails against the first version of the fix.

## Risks and verification checklist

- [ ] Device: connect AA with the adapter powered off. Expected: the error toast, the spinner
  ends, and the phone overlay closes without waiting for its timeout.
- [ ] Device: connect, disconnect and reconnect at once (the adapter is still holding the old
  link). Expected: logcat shows `Connect attempt 1 ... Retrying.` and then a connected session.
- [ ] A refused connect now takes up to ~2 s longer before it is reported, which is the cost of
  the retries.

## Out of scope

- ObdMetrics' swallowing of the connect failure (its `Lifecycle` contract). The app works around
  it here.
- Reflection fallbacks such as `createRfcommSocket(1)` or insecure sockets. Add one only if a
  device log shows the retries are not enough.
