const { http, https } = require('follow-redirects');

/** Public players can publish CSP headers above Node's 16 KiB default. Keep a finite bound. */
const htmlTransport = {
  request(options, callback) {
    const transport = options.protocol === 'https:' ? https : http;
    return transport.request({ ...options, maxHeaderSize: 64 * 1024 }, callback);
  },
};

module.exports = { htmlTransport };
