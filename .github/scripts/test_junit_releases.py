"""Test release discovery and selection."""

import io
import unittest
from contextlib import redirect_stderr
from email.message import Message
from unittest.mock import patch
from urllib.error import HTTPError

import junit_releases
from junit_releases import CACHE_PREFIX, METADATA_URL, select_versions


class MetadataFetchTest(unittest.TestCase):
    @patch("junit_releases.time.sleep")
    @patch("junit_releases.urllib.request.urlopen")
    def test_retries_rate_limits_with_increasing_delays(self, urlopen, sleep):
        urlopen.side_effect = [
            HTTPError(METADATA_URL, 429, "Too Many Requests", None, None),
            HTTPError(METADATA_URL, 429, "Too Many Requests", None, None),
            io.BytesIO(b"<metadata/>"),
        ]

        with redirect_stderr(io.StringIO()):
            self.assertEqual(junit_releases.fetch_metadata(), b"<metadata/>")

        self.assertEqual(urlopen.call_count, 3)
        self.assertEqual([call.args[0] for call in sleep.call_args_list], [5, 10])

    @patch("junit_releases.time.time", return_value=30.25)
    @patch("junit_releases.time.sleep")
    @patch("junit_releases.urllib.request.urlopen")
    def test_waits_at_least_as_long_as_retry_after(self, urlopen, sleep, _clock):
        for retry_after, delay in (
            ("60", 60),
            ("Thu, 01 Jan 1970 00:01:00 GMT", 30),
            ("Thu Jan  1 00:01:00 1970", 30),
            ("2", 5),
            ("Thu, 01 Jan 1970 00:00:00 GMT", 5),
            ("invalid", 5),
        ):
            with self.subTest(retry_after=retry_after), redirect_stderr(io.StringIO()):
                headers = Message()
                headers["Retry-After"] = retry_after
                urlopen.side_effect = [
                    HTTPError(METADATA_URL, 429, "Too Many Requests", headers, None),
                    io.BytesIO(b"<metadata/>"),
                ]
                sleep.reset_mock()

                self.assertEqual(junit_releases.fetch_metadata(), b"<metadata/>")

                sleep.assert_called_once_with(delay)

    @patch("junit_releases.time.sleep")
    @patch("junit_releases.urllib.request.urlopen")
    def test_stops_after_four_retries(self, urlopen, sleep):
        urlopen.side_effect = [
            HTTPError(METADATA_URL, 429, "Too Many Requests", None, None)
            for _ in range(5)
        ]

        with redirect_stderr(io.StringIO()), self.assertRaises(HTTPError) as failure:
            junit_releases.fetch_metadata()

        self.addCleanup(failure.exception.close)
        self.assertEqual(failure.exception.code, 429)
        self.assertEqual(urlopen.call_count, 5)
        self.assertEqual([call.args[0] for call in sleep.call_args_list], [5, 10, 20, 40])

    @patch("junit_releases.time.sleep")
    @patch("junit_releases.urllib.request.urlopen")
    def test_propagates_other_http_errors_immediately(self, urlopen, sleep):
        error = HTTPError(METADATA_URL, 404, "Not Found", None, None)
        self.addCleanup(error.close)
        urlopen.side_effect = error

        with self.assertRaises(HTTPError) as failure:
            junit_releases.fetch_metadata()

        self.assertIs(failure.exception, error)
        urlopen.assert_called_once()
        sleep.assert_not_called()


class ReleaseSelectionTest(unittest.TestCase):
    def test_orders_prereleases_before_the_final_release(self):
        versions = ["6.2.0", "6.2.0-RC2", "6.2.0-M10", "6.2.0-RC1", "6.2.0-M2"]
        self.assertEqual(
            select_versions(versions, "6.1.3"),
            ["6.2.0-M2", "6.2.0-M10", "6.2.0-RC1", "6.2.0-RC2", "6.2.0"],
        )

    def test_keeps_all_unseen_new_releases_across_minor_and_major_lines(self):
        self.assertEqual(
            select_versions(["6.1.4", "6.2.0-M1", "7.0.0-M1", "6.1.4"], "6.1.3"),
            ["6.1.4", "6.2.0-M1", "7.0.0-M1"],
        )

    def test_ignores_old_unsupported_and_successfully_tested_versions(self):
        self.assertEqual(
            select_versions(
                ["5.14.0", "6.1.2", "6.1.3", "6.2.0-SNAPSHOT", "6.2.0-beta1", "6.2.0-M1", "6.2.0-M2"],
                "6.1.3", {CACHE_PREFIX + "6.2.0-M1"},
            ),
            ["6.2.0-M2"],
        )

    def test_manual_run_retests_a_known_version_even_at_the_baseline(self):
        self.assertEqual(
            select_versions([], "6.1.3", {CACHE_PREFIX + "6.1.3"}, requested="6.1.3"),
            ["6.1.3"],
        )

    def test_rejects_invalid_manual_versions(self):
        for version in ["6.2.0-SNAPSHOT", "6.2.0-M0", "6.2.0; echo injected", "../6.2.0"]:
            with self.subTest(version=version), self.assertRaises(ValueError):
                select_versions([], "6.1.3", requested=version)

    def test_rejects_older_major_versions_for_this_test_suite(self):
        with self.assertRaises(ValueError):
            select_versions([], "6.1.3", requested="5.12.0")

    def test_final_release_is_newer_than_its_milestone_baseline(self):
        self.assertEqual(select_versions(["6.2.0-M1", "6.2.0"], "6.2.0-M1"), ["6.2.0"])


if __name__ == "__main__":
    unittest.main()
