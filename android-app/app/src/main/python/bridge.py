"""Bridge between MainActivity (Java) and the unchanged AYAT GLORY A/main.py.

- Java pushes typed lines with push_input(); main.py's input() consumes them.
- print()/stdout/stderr from main.py are queued and drained by Java.
- main.py itself is NOT modified. CI copies AYAT GLORY A/*.py next to this
  file at APK build time, so `import main` / `runpy.run_module("main")` works.
"""
import os
import queue
import runpy
import shutil
import threading
import traceback

_in_q = queue.Queue()
_out_q = queue.Queue()
_thread = None


class _Input:
    encoding = "utf-8"
    errors = "strict"

    def readline(self, size=-1):
        line = _in_q.get()  # blocks until SEND / quick button in the app
        if not line.endswith("\n"):
            line += "\n"
        return line

    def read(self, size=-1):
        return self.readline()

    def __iter__(self):
        return self

    def __next__(self):
        return self.readline()

    def isatty(self):
        return False


class _Output:
    encoding = "utf-8"
    errors = "strict"

    def __init__(self, real):
        self._real = real

    def write(self, data):
        if data:
            _out_q.put(str(data))
        return len(data) if data else 0

    def writelines(self, lines):
        for line in lines:
            self.write(line)

    def flush(self):
        pass

    def isatty(self):
        return False

    def fileno(self):
        # colorama / aiohttp probing: pretend there is no real tty fd.
        raise OSError("no fileno in app terminal")


def push_input(text):
    _in_q.put(str(text))


def drain_output():
    chunks = []
    while True:
        try:
            chunks.append(_out_q.get_nowait())
        except queue.Empty:
            break
    return "".join(chunks)


def is_running():
    return _thread is not None and _thread.is_alive()


def _copy_bundled_json(files_dir):
    """Copy non-secret .json sitting next to bridge.py into the writable
    app dir (main.py opens relative paths like clan_state.json)."""
    try:
        src_dir = os.path.dirname(os.path.abspath(__file__))
        for name in os.listdir(src_dir):
            if name.endswith(".json"):
                dst = os.path.join(files_dir, name)
                if not os.path.exists(dst):
                    shutil.copyfile(os.path.join(src_dir, name), dst)
    except Exception:
        pass  # missing json is main.py's business; traceback will show it


def start(files_dir):
    global _thread
    if is_running():
        return "already-running"
    _copy_bundled_json(files_dir)

    def runner():
        try:
            os.chdir(files_dir)  # writable; relative .json writes persist here
            sys.stdin = _Input()
            sys.stdout = _Output(sys.__stdout__)
            sys.stderr = _Output(sys.__stderr__)
            runpy.run_module("main", run_name="__main__", alter_sys=False)
            _out_q.put("\n[AYAT] main.py sesh.\n")
        except SystemExit as e:
            _out_q.put("\n[AYAT] main.py exit: %s\n" % (e.code,))
        except Exception:
            _out_q.put("\n[AYAT] main.py error:\n" + traceback.format_exc())

    import sys  # runner uses sys; module-level import kept in _copy helper scope
    _thread = threading.Thread(target=runner, daemon=True, name="ayat-main")
    _thread.start()
    return "started"
