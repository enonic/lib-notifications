/**
 * Push notifications related functions.
 *
 * @example
 * var notificationsLib = require('/lib/notifications');
 *
 * @module notifications
 */

/**
 * Generate a VAPID public/private key pair.
 *
 * @returns {Object} Returns an object with a new key pair.
 */
exports.generateKeyPair = function () {
    var bean = __.newBean('com.enonic.lib.notifications.KeyPairGenerationBean');
    var keyPairObj = bean.generateKeyPair();
    return __.toNativeObject(keyPairObj);
};

/**
 * Send a push notification to a client.
 *
 * @param {object} notification JSON with the parameters.
 * @param {string} notification.publicKey VAPID public key.
 * @param {string} notification.privateKey VAPID private key.
 * @param {string} notification.endpoint The Push service endpoint URL, received as part of the Subscription data.
 * @param {string} notification.auth The auth key received as part of the Subscription data.
 * @param {string} notification.receiverKey The p256dh key received as part of the Subscription data.
 * @param {string|object} [notification.payload] Message payload to send.
 * @param {string} [notification.subject] Optional VAPID "sub" claim — a mailto: or https: contact URI.
 * @returns {status} Response status from the HTTP request made. 2xx if the notification is successfully sent (e.g. 201 CREATED).
 */
exports.send = function (notification) {
    var payload = notification.payload == null ? '' : notification.payload;
    if (typeof payload === 'object') {
        payload = JSON.stringify(payload);
    }

    checkRequired(notification, 'endpoint');
    checkRequired(notification, 'publicKey');
    checkRequired(notification, 'privateKey');
    checkRequired(notification, 'auth');
    checkRequired(notification, 'receiverKey');

    var pushBean = __.newBean('com.enonic.lib.notifications.PushBean');
    pushBean.setPublicKey(notification.publicKey);
    pushBean.setPrivateKey(notification.privateKey);
    pushBean.setEndpoint(notification.endpoint);
    pushBean.setAuth(notification.auth);
    pushBean.setReceiverKey(notification.receiverKey);
    pushBean.setPayload(payload);
    pushBean.setSubject(__.nullOrValue(notification.subject));

    return __.toNativeObject(pushBean.send());
};

/**
 * Send a push notification to a client. The notification will be sent asynchronously.
 * This function returns immediately.
 *
 * The callbacks run on a background thread in the caller's context (user, repository, branch).
 * With GraalJS they run after the calling script has finished; with Nashorn they can run at any
 * time, even before the code after sendAsync. Do not assume either order. Do not wait for them from the calling script, and do not
 * rely on them in tasks.
 *
 * @param {object} notification JSON with the parameters.
 * @param {string} notification.publicKey VAPID public key.
 * @param {string} notification.privateKey VAPID private key.
 * @param {string} notification.endpoint The Push service endpoint URL, received as part of the Subscription data.
 * @param {string} notification.auth The auth key received as part of the Subscription data.
 * @param {string} notification.receiverKey The p256dh key received as part of the Subscription data.
 * @param {string|object} [notification.payload] Message payload to send.
 * @param {string} [notification.subject] Optional VAPID "sub" claim — a mailto: or https: contact URI.
 * @param {function} notification.success A function to be called if the sending succeeds. The function gets passed the status from the HTTP request made.
 * @param {function} notification.error A function to be called if the sending fails. The function gets passed the status from the HTTP request made, or 0 if the request could not be made.
 */
exports.sendAsync = function (notification) {
    var payload = notification.payload == null ? '' : notification.payload;
    if (typeof payload === 'object') {
        payload = JSON.stringify(payload);
    }

    checkRequired(notification, 'endpoint');
    checkRequired(notification, 'publicKey');
    checkRequired(notification, 'privateKey');
    checkRequired(notification, 'auth');
    checkRequired(notification, 'receiverKey');

    var pushBean = __.newBean('com.enonic.lib.notifications.PushBean');
    pushBean.setPublicKey(notification.publicKey);
    pushBean.setPrivateKey(notification.privateKey);
    pushBean.setEndpoint(notification.endpoint);
    pushBean.setAuth(notification.auth);
    pushBean.setReceiverKey(notification.receiverKey);
    pushBean.setPayload(payload);
    pushBean.setSubject(__.nullOrValue(notification.subject));
    pushBean.setSuccess(__.nullOrValue(notification.success));
    pushBean.setError(__.nullOrValue(notification.error));

    return __.toNativeObject(pushBean.sendAsync());
};

function checkRequired(params, name) {
    if (params[name] === undefined) {
        throw "Parameter '" + name + "' is required";
    }
}
