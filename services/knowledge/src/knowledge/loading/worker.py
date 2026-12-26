"""Works through the list of loads in the background."""

import logging
import threading

from knowledge.loading import queue
from knowledge.loading.service import load
from knowledge.platform.database import queue_transaction

log = logging.getLogger(__name__)
PAUSE_SECONDS = 1.0


class LoadWorker:
    """One thread that loads collections until the service stops."""

    def __init__(self) -> None:
        self._stop = threading.Event()
        self._thread = threading.Thread(target=self._run, name="load-worker", daemon=True)

    def start(self) -> None:
        """Starts to look for work."""
        self._thread.start()

    def ask_to_stop(self) -> None:
        """No new load begins after this."""
        self._stop.set()

    def wait_for_end(self) -> None:
        """Finishes the current load. If there is no time for that, another worker repeats it."""
        self._thread.join(timeout=20)

    def _run(self) -> None:
        while not self._stop.is_set():
            try:
                did_work = work_once()
            except Exception:
                log.exception("The worker could not look for work")
                did_work = False
            if not did_work:
                self._stop.wait(PAUSE_SECONDS)


def work_once() -> bool:
    """Does the next load. Returns false if there is nothing to do."""
    with queue_transaction() as connection:
        queue.add_due(connection)
        job = queue.take_next(connection)
    if job is None:
        return False
    try:
        load(job)
    except Exception:
        log.exception("The collection %s could not be loaded yet", job.collection_id)
        with queue_transaction() as connection:
            queue.try_later(connection, job)
        return True
    with queue_transaction() as connection:
        queue.finish(connection, job)
    return True
