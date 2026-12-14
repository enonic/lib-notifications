var notificationsLib = require('/lib/notifications');

// Starts the send and returns at once. The callbacks report to a Java recorder: the test waits for
// them in Java after this function has returned, the way a controller hands back its context.
exports.sendAsync = function (endpoint, recorder) {
    notificationsLib.sendAsync({
        privateKey: 'SmItipweO3J9uzT927AhxVBtBvmJFk4CGD2Y7e5Qjnk',
        publicKey: 'BBfc7IpYHxS2OE2mX8L7XWYrqSBrAPYhZMjN5_Eszb3sWzlEGBzq1U4bupGAuuyD9Y9u2lmgCU2VmdP1H8iJsuw',
        endpoint: endpoint,
        auth: 'tkCu6tlXTgcWMVgW7z9qQA==',
        receiverKey: 'BKHSDNB3huPof8GdBXZNKePUrFL4NNabghAHvZqtP0oqJ0rJRgGn4RKKJ-sQtGLphyRfJsUEz9qJWEYeKXXiei4=',
        payload: {
            message: 'Hello'
        },
        success: function (status) {
            recorder.record('success', status);
        },
        error: function (status) {
            recorder.record('error', status);
        }
    });
};

exports.sendAsyncFailingSuccessCallback = function (endpoint, recorder) {
    notificationsLib.sendAsync({
        privateKey: 'SmItipweO3J9uzT927AhxVBtBvmJFk4CGD2Y7e5Qjnk',
        publicKey: 'BBfc7IpYHxS2OE2mX8L7XWYrqSBrAPYhZMjN5_Eszb3sWzlEGBzq1U4bupGAuuyD9Y9u2lmgCU2VmdP1H8iJsuw',
        endpoint: endpoint,
        auth: 'tkCu6tlXTgcWMVgW7z9qQA==',
        receiverKey: 'BKHSDNB3huPof8GdBXZNKePUrFL4NNabghAHvZqtP0oqJ0rJRgGn4RKKJ-sQtGLphyRfJsUEz9qJWEYeKXXiei4=',
        success: function (status) {
            recorder.record('success', status);
            throw new Error('callback failure');
        },
        error: function (status) {
            recorder.record('error', status);
        }
    });
};
