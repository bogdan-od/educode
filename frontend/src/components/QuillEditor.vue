<template>
    <div>
        <div ref="editor" class="quill_text_editor"></div>
    </div>
</template>

<script scoped>
import Quill from 'quill';
import 'quill/dist/quill.snow.css';

export default {
    name: 'QuillEditor',
    props: {
        value: {
            type: String,
            default: '',
        },
        onUpdate: {
            type: Function,
            default: () => {},
        }
    },
    mounted() {
    this.quill = new Quill(this.$refs.editor, {
            theme: 'snow',
            modules: {
                toolbar: [
                    ['bold', 'italic', 'underline', 'strike'],
                    [{'list': 'ordered'}, {'list': 'bullet'}],
                    [{'align': []}],
                    ['link'],
                ],
            },
        });

        this.quill.root.innerHTML = this.value;

        this.quill.on('text-change', () => {
            const html = this.quill.root.innerHTML;
            this.onUpdate(html);
        });
    },
    watch: {
        value(newValue) {
            if (newValue !== this.quill.root.innerHTML) {
                this.quill.root.innerHTML = newValue;
            }
        },
    },
}
</script>

<style lang="scss" scoped>
div {
    height: 500px;
    width: 100%;
    margin-bottom: 50px;
}

:deep(.ql-toolbar) {
    background-color: #fff6;
}

:deep(.ql-tooltip > input:nth-child(2)) {
    color: #333;
}
</style>