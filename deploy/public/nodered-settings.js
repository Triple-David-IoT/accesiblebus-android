// Node-RED settings of a public deployment: the defaults of the image plus a password on the
// editor and its admin API (user "admin"; bcrypt hash in NODE_RED_ADMIN_HASH). The dashboard
// (/dashboard) stays open.
const base = require("/usr/src/node-red/node_modules/node-red/settings.js");

if (!process.env.NODE_RED_ADMIN_HASH) {
  throw new Error("NODE_RED_ADMIN_HASH is not set: see deploy/public/README.md");
}

module.exports = {
  ...base,
  adminAuth: {
    type: "credentials",
    users: [{ username: "admin", password: process.env.NODE_RED_ADMIN_HASH, permissions: "*" }],
  },
};
