import runpy
import threading
import time
import updater


_stop = False


def _run_app():
    try:
        # Ensure repo is up-to-date before running
        updater.update_repo()
        # If the repo contains an app.py, run it; otherwise run local app.py
        try:
            runpy.run_path('repo/app.py', run_name='__main__')
        except FileNotFoundError:
            runpy.run_path('app.py', run_name='__main__')
    except Exception as e:
        print('Runner exception:', e)


def start():
    t = threading.Thread(target=_run_app, daemon=True)
    t.start()


def stop():
    global _stop
    _stop = True
