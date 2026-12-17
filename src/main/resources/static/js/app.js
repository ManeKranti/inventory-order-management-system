document.addEventListener('DOMContentLoaded', function () {

    // Delete confirmation dialog: the button that opens it tells us what to delete
    var deleteModal = document.getElementById('deleteModal');
    if (deleteModal) {
        deleteModal.addEventListener('show.bs.modal', function (event) {
            var button = event.relatedTarget;
            document.getElementById('deleteForm').setAttribute('action', button.getAttribute('data-delete-url'));
            document.getElementById('deleteItemName').textContent = button.getAttribute('data-delete-name');
            document.getElementById('deleteItemHint').textContent = button.getAttribute('data-delete-hint') || '';
        });
    }

    // Success messages close by themselves after 5 seconds
    document.querySelectorAll('.alert-success').forEach(function (alertElement) {
        setTimeout(function () {
            bootstrap.Alert.getOrCreateInstance(alertElement).close();
        }, 5000);
    });
});