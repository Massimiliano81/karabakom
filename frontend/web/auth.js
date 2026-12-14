// SPDX-License-Identifier: Apache-2.0
// The authorization code returns only to the same-origin Studio document.
const destination = new URL('./', location.href);
destination.search = location.search;
location.replace(destination.href);
