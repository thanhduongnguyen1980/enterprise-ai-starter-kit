import { makeStyles, tokens } from '@fluentui/react-components';

/**
 * Overrides Fluent UI v9 <Table>'s default `table-layout: fixed` via Griffel atomic
 * mergeClasses so columns size naturally and scroll cleanly inside local `overflow-x-auto`
 * containers on portrait mobile (375px-414px) instead of overlapping adjacent columns.
 */
export const useFlatTableStyles = makeStyles({
  table: {
    tableLayout: 'auto',
    width: '100%',
  },
  minW520: {
    minWidth: '520px',
  },
  minW560: {
    minWidth: '560px',
  },
  minW640: {
    minWidth: '640px',
  },
  headerCell: {
    paddingTop: tokens.spacingVerticalS,
    paddingBottom: tokens.spacingVerticalS,
    paddingLeft: tokens.spacingHorizontalM,
    paddingRight: tokens.spacingHorizontalM,
    whiteSpace: 'nowrap',
  },
  headerCellRight: {
    textAlign: 'right',
    '& > .fui-TableHeaderCell__button': {
      justifyContent: 'flex-end',
    },
  },
  cell: {
    paddingTop: tokens.spacingVerticalS,
    paddingBottom: tokens.spacingVerticalS,
    paddingLeft: tokens.spacingHorizontalM,
    paddingRight: tokens.spacingHorizontalM,
    verticalAlign: 'middle',
  },
});
