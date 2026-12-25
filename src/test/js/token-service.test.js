const assert = require('node:assert/strict');
const fs = require('node:fs');
const test = require('node:test');
const vm = require('node:vm');

function makeTokenService(cookieSetting, storedToken = null) {
    const factories = {};
    const app = {
        factory(name, definition) { factories[name] = definition; return this; },
        config() { return this; },
        run() { return this; },
        controller() { return this; },
        constant() { return this; }
    };
    vm.runInNewContext(fs.readFileSync('src/main/resources/static/js/tingo.js', 'utf8'), {
        angular: { module: () => app }
    });
    const calls = [];
    const window = {
        document: { body: { getAttribute: () => cookieSetting } },
        localStorage: { getItem: () => storedToken, setItem() {}, removeItem() {} }
    };
    const cookies = {
        put(name, value, options) { calls.push({name, value, secure: options.secure}); },
        remove() {}
    };
    const definition = factories.TokenService;
    return { service: definition[definition.length - 1](window, cookies), calls };
}

test('authentication cookie is secure by default and in production', () => {
    for (const setting of [null, 'true']) {
        const {service, calls} = makeTokenService(setting);
        service.setToken('token');
        assert.equal(calls[0].name, 'tingo-token-cookie');
        assert.equal(calls[0].secure, true);
    }
});

test('local development may explicitly disable secure cookie', () => {
    const {service, calls} = makeTokenService('false');
    service.setToken('token');
    assert.equal(calls[0].secure, false);
});

test('reissues an existing token cookie with the secure setting', () => {
    const {service, calls} = makeTokenService('true', 'existing-token');
    assert.equal(service.getToken(), 'existing-token');
    assert.equal(calls[0].value, 'existing-token');
    assert.equal(calls[0].secure, true);
});
