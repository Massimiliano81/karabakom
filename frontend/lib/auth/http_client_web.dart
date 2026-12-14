// SPDX-License-Identifier: Apache-2.0
import 'package:http/browser_client.dart';
import 'package:http/http.dart' as http;

http.Client createAuthClient() => BrowserClient()..withCredentials = true;
