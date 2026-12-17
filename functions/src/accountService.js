"use strict";

const { PaymentHttpError } = require("./paymentService");

/**
 * In-app account deletion. Every step is safe to repeat, so a call that stopped halfway can be sent again.
 * Payment records are kept; everything else the user stored is removed.
 */
function createAccountService({ store, deleteAuthUser }) {
  async function deleteAccount({ uid, confirm }) {
    if (confirm !== "DELETE") {
      throw new PaymentHttpError(
        400,
        "CONFIRMATION_REQUIRED",
        'Account deletion requires {"confirm":"DELETE"}.'
      );
    }
    try {
      await store.deleteAccountData(uid);
      await deleteAuthUser(uid);
    } catch (err) {
      // A repeated call finds no sign-in account: that is the wanted end state.
      if (!err || err.code !== "auth/user-not-found") {
        // The account still works, so it must not stay marked as deleted.
        await store.clearDeletedAccountMarker(uid).catch(() => {});
        throw new PaymentHttpError(
          500,
          "ACCOUNT_DELETE_INCOMPLETE",
          "The account could not be deleted completely. Please try again."
        );
      }
    }
    return { deleted: true };
  }

  return { deleteAccount };
}

module.exports = {
  createAccountService,
};
