<template>
    <RouterLink v-if="to != ''" :to="to" :class="{'active': active, 'underline': line}">
        <slot></slot>
    </RouterLink>
    <a v-else :href="href" :class="{'active': active, 'underline': line}">
        <slot></slot>
    </a>
</template>

<style lang="scss" scoped>
    a {
        color: var(--text-color);
        position: relative;
        text-decoration: none;

        &::after, &.underline:hover::after {
            content: '';
            position: absolute;
            display: block;
            height: 3px;
            background-color: var(--text-color);
            border-radius: 10px;
            transition: all 0.2s cubic-bezier(.67,.02,.67,1.52);
            bottom: -3px;
            width: 0%;
            left: 50%;
        }

        &.active::after {
            width: 20%;
            left: 40%;
        }

        &:hover::after, &.underline::after {
            width: 100%;
            left: 0%;
        }
    }
</style>

<script scoped>
export default {
    name: "Link",
    props: {
        to: { type: String, required: false, default: "" },
        href: { type: String, required: false, default: "" },
        active: { type: Boolean, default: false },
        line: { type: Boolean, default: false },
    },
}
</script>