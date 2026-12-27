import os
import unittest
from unittest import mock

from couch_remote_agent import uinput_device as ud
from couch_remote_agent.keymap import BUTTON_CODES, KEY_CODES

A = KEY_CODES["KEY_A"]
SHIFT = KEY_CODES["KEY_LEFTSHIFT"]
LEFT_BUTTON = BUTTON_CODES["left"]
SYN = (ud.EV_SYN, ud.SYN_REPORT, 0)
LOGGER = "couch_remote_agent.input"


class DryRunBackendTest(unittest.TestCase):
    def test_events_and_log_lines(self):
        backend = ud.create_backend(dry_run=True)
        with self.assertLogs(LOGGER, "INFO") as logs:
            backend.key(A, True)
            backend.key(A, False)
            backend.key(LEFT_BUTTON, True)
            backend.key(999, True)
            backend.move(3, -4)
            backend.scroll(0, 2)
        self.assertEqual(
            [r.getMessage() for r in logs.records],
            ["key KEY_A down", "key KEY_A up", "key BTN_LEFT down", "key 999 down",
             "move dx=3 dy=-4", "scroll dx=0 dy=2"],
        )
        self.assertEqual(backend.events[-2:], [("move", 3, -4), ("scroll", 0, 2)])
        self.assertEqual(backend.events[0], ("key", A, True))

    def test_release_all_releases_held_keys_then_marks(self):
        backend = ud.DryRunBackend()
        backend.key(SHIFT, True)
        backend.key(A, True)
        backend.key(LEFT_BUTTON, True)
        backend.key(LEFT_BUTTON, False)
        backend.events.clear()
        with self.assertLogs(LOGGER, "INFO") as logs:
            backend.release_all()
        self.assertEqual(
            backend.events, [("key", A, False), ("key", SHIFT, False), ("release_all",)]
        )
        self.assertEqual(logs.records[-1].getMessage(), "release_all")
        backend.events.clear()
        backend.release_all()
        self.assertEqual(backend.events, [("release_all",)])

    def test_close_releases_once(self):
        backend = ud.DryRunBackend()
        backend.key(A, True)
        backend.close()
        backend.close()
        self.assertEqual(backend.events.count(("release_all",)), 1)
        self.assertIn(("key", A, False), backend.events)


class HelperTest(unittest.TestCase):
    def test_ioctl_numbers(self):
        self.assertEqual(ud.UI_DEV_CREATE, 0x5501)
        self.assertEqual(ud.UI_DEV_DESTROY, 0x5502)
        self.assertEqual(ud.UI_DEV_SETUP, 0x405C5503)
        self.assertEqual(ud.UI_SET_EVBIT, 0x40045564)
        self.assertEqual(ud.UI_SET_KEYBIT, 0x40045565)
        self.assertEqual(ud.UI_SET_RELBIT, 0x40045566)

    def test_struct_sizes(self):
        self.assertEqual(ud.UINPUT_SETUP.size, 92)
        self.assertEqual(ud.UINPUT_USER_DEV.size, 1116)

    def test_pack_event(self):
        packed = ud.pack_event(ud.EV_REL, ud.REL_WHEEL, -1)
        self.assertEqual(ud.INPUT_EVENT.unpack(packed), (0, 0, 2, 8, -1))


class UinputBackendFakeKernelTest(unittest.TestCase):
    """Drives UinputBackend with the system calls replaced."""

    def setUp(self):
        self.writes = []
        self.ioctls = []
        self.fail_setup = False
        patches = [
            mock.patch.object(ud.os, "open", return_value=42),
            mock.patch.object(ud.os, "close"),
            mock.patch.object(ud.os, "write", side_effect=self._write),
            mock.patch.object(ud.fcntl, "ioctl", side_effect=self._ioctl),
            mock.patch.object(ud.time, "sleep"),
        ]
        self.open, self.close, *_ = [p.start() for p in patches]
        self.addCleanup(mock.patch.stopall)

    def _write(self, fd, data):
        self.writes.append(data)
        return len(data)

    def _ioctl(self, fd, request, arg=0):
        if request == ud.UI_DEV_SETUP and self.fail_setup:
            raise OSError(22, "Invalid argument")
        self.ioctls.append((request, arg))

    def _events(self):
        events = [ud.INPUT_EVENT.unpack(w)[2:] for w in self.writes]
        self.writes.clear()
        return events

    def test_setup(self):
        ud.UinputBackend()
        enabled = {arg for req, arg in self.ioctls if req == ud.UI_SET_KEYBIT}
        self.assertEqual(enabled, {*KEY_CODES.values(), *BUTTON_CODES.values()})
        self.assertEqual(self.ioctls[-1][0], ud.UI_DEV_CREATE)
        setup = dict(self.ioctls)[ud.UI_DEV_SETUP]
        bustype, _, _, _, name, _ = ud.UINPUT_SETUP.unpack(setup)
        self.assertEqual((bustype, name.rstrip(b"\0")), (6, b"Couch Remote virtual input"))
        self.assertEqual(self.writes, [])

    def test_legacy_fallback(self):
        self.fail_setup = True
        ud.UinputBackend()
        self.assertEqual([len(w) for w in self.writes], [ud.UINPUT_USER_DEV.size])
        self.assertEqual(self.ioctls[-1][0], ud.UI_DEV_CREATE)

    def test_events(self):
        backend = ud.UinputBackend()
        backend.key(A, True)
        self.assertEqual(self._events(), [(ud.EV_KEY, A, 1), SYN])
        backend.move(5, 0)
        self.assertEqual(self._events(), [(ud.EV_REL, ud.REL_X, 5), SYN])
        backend.scroll(2, 3)
        self.assertEqual(
            self._events(),
            [(ud.EV_REL, ud.REL_HWHEEL, 2), (ud.EV_REL, ud.REL_WHEEL, -3), SYN],
        )
        backend.move(0, 0)
        self.assertEqual(self._events(), [])

    def test_close_releases_destroys_and_is_idempotent(self):
        backend = ud.UinputBackend()
        backend.key(A, True)
        self.writes.clear()
        backend.close()
        backend.close()
        self.assertEqual(self._events(), [(ud.EV_KEY, A, 0), SYN])
        self.assertEqual(self.ioctls[-1][0], ud.UI_DEV_DESTROY)
        self.close.assert_called_once_with(42)

    def test_open_failure_is_explained(self):
        self.open.side_effect = PermissionError(13, "Permission denied")
        with self.assertRaisesRegex(ud.UinputUnavailable, "install.sh.*udev"):
            ud.create_backend(dry_run=False)
        self.close.assert_not_called()


@unittest.skipUnless(os.access(ud.UINPUT_PATH, os.W_OK), "/dev/uinput is not writable")
class UinputIntegrationTest(unittest.TestCase):
    def test_create_use_destroy(self):
        # Harmless input only: a Shift tap and a one-pixel round trip.
        backend = ud.UinputBackend()
        try:
            backend.key(SHIFT, True)
            backend.key(SHIFT, False)
            backend.move(1, 0)
            backend.move(-1, 0)
        finally:
            backend.close()


if __name__ == "__main__":
    unittest.main()
