package gatesofhumanity.elements;

import gatesofhumanity.ephemeris.Ephemeris;
import gatesofhumanity.models.*;
import rife.engine.Context;
import rife.template.Template;

import java.time.Duration;
import java.time.Instant;
import java.time.Period;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.*;

import static gatesofhumanity.elements.ExplorePanel.*;

/**
 * The Explore panel below a chart: an introduction to each part of it.
 */
public class WheelExplore extends WheelImage {
    private Context context_;
    // the rows of planets below the wheel, and their planets by the gate they're in, which the
    // other items relate to
    private final List<Row> rows_ = new ArrayList<>();
    private final Map<Integer, List<String>> planetsByGate_ = new HashMap<>();
    // the lines of each row, fixed in exaltation or detriment as the wheel shows them
    private List<ActivatedGates> fixings_ = List.of();
    private static final Duration UPCOMING_WITHIN = Duration.ofDays(365);
    private static final Duration BIRTH_TIME_WITHIN = Duration.ofHours(3);
    private static final DateTimeFormatter CLOCK_FORMAT = DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH);
    private static final DateTimeFormatter DAY_CLOCK_FORMAT = DateTimeFormatter.ofPattern("MMMM d, h:mm a", Locale.ENGLISH);
    // a moment within a sentence, the image writes it with an @
    private static final DateTimeFormatter SENTENCE_FORMAT = DateTimeFormatter.ofPattern("E, MMMM d, yyyy 'at' h:mm a z", Locale.ENGLISH);

    // a row of planets below the wheel, of the transits when its planets are there for everyone
    // the person is 1 or 2 in a connection, 0 for the transits and a birth chart
    private record Row(List<Position> positions, int number, int person, String name, String side, List<String> introductions, boolean transit) {
        String label() {
            return person == 0 ? side : name + ", " + side;
        }

        // a planet of the row within a sentence
        String planet(Planet planet) {
            return "the " + (transit ? "transit" : side) + " " + planetName(planet);
        }
    }

    // the image that's loaded with the panel explains errors
    @Override
    protected void printError(Context c, String message) {
    }

    private More more(LearnTopic topic, String section) {
        return More.of(context_, site, topic, section);
    }

    @Override
    public void process(Context c) {
        context_ = c;
        if (!prepare(c)) {
            return;
        }
        var chart = ChartType.of(type);
        var t = ExplorePanel.start(c, site, "chart",
            "guide." + (chart == ChartType.TRANSIT ? "transit" : chart.parameter_.replace('-', '_')), chart.page_.heading(), "intro.chart", "intro.bodygraph");
        var footer = new Footer();
        var charts = prepareCharts(t, chart, footer);
        switch (chart) {
            case BIRTH -> {
                var birth = charts.first();
                fixings_ = activations(charts);
                addRow(birth.personality().positions(), 1, 0, null, "Personality", List.of("about.planets", "about.planets.personality"));
                addRow(birth.design().positions(), 2, 0, null, "Design", List.of("about.planets.design"));
                chartSection(t, "");
                birthSections(t, birth, 1, 2, Set.of(), Set.of(), List.of());
                birthTimeSection(t);
                openSections(t);
            }
            case BIRTH_TRANSIT -> {
                // the wheel only draws the transits once the birth chart is known
                if (charts.first() == null) {
                    return;
                }
                var transit = charts.first();
                var birth = charts.second();
                fixings_ = activations(charts);
                addTransitRow(transit.personality().positions());
                addRow(birth.personality().positions(), 3, 0, null, "Personality", List.of("about.planets.personality"));
                addRow(birth.design().positions(), 4, 0, null, "Design", List.of("about.planets.design"));
                chartSection(t, ".birth_transit");
                var completed = Analysis.completedByTransits(transit, List.of(birth));
                birthSections(t, birth, 3, 4, Analysis.definedCentersWithTransits(transit, List.of(birth)), Analysis.definedCenters(Analysis.gates(transit)), completed);
                completedSection(t, completed, "Completed channels", "about.transits.birth");
                upcomingSection(t, birth);
                cyclesSection(t);
                openSections(t);
            }
            case CONNECTION_TRANSIT -> {
                // the wheel only draws the transits once both birth charts are known
                if (charts.first() == null) {
                    return;
                }
                var transit = charts.first();
                var first = charts.second();
                var second = charts.third();
                fixings_ = activations(charts);
                var first_name = firstPerson();
                var second_name = secondPerson();
                addTransitRow(transit.personality().positions());
                addRow(first.personality().positions(), 3, 1, first_name, "Personality", List.of("about.planets.personality"));
                addRow(first.design().positions(), 4, 1, first_name, "Design", List.of("about.planets.design"));
                addRow(second.personality().positions(), 5, 2, second_name, "Personality", List.of("about.planets.personality"));
                addRow(second.design().positions(), 6, 2, second_name, "Design", List.of("about.planets.design"));
                chartSection(t, ".connection_transit");
                personSection(t, "person.1", first_name, first);
                personSection(t, "person.2", second_name, second);
                var completed = Analysis.completedByTransits(transit, List.of(first, second));
                var connection = Connection.of(first, second);
                var with_transits = Analysis.definedCentersWithTransits(transit, List.of(first, second));
                connectionSection(t, connection, with_transits, completed, first_name, second_name);
                completedSection(t, completed, "Completed for two people", "about.transits.connection");
                connectionCentersSection(t, first, second, connection, with_transits, Analysis.definedCenters(Analysis.gates(transit)), first_name);
                openSections(t);
            }
            case TRANSIT -> {
                var transit = charts.first();
                fixings_ = activations(charts);
                addTransitRow(transit.personality().positions());
                var gates = Analysis.gates(transit);
                chartSection(t, ".transit");
                startSection(t);
                item(t, "centers", "Defined centers", centerNames(Analysis.definedCenters(gates)), more(LearnTopic.TRANSITS, "Defined centers"), "about.transits", "about.transits.centers");
                endSection(t, "Transits", "about.transits");
                transitCentersSection(t, Analysis.definedCenters(gates));
                channelsSection(t, Analysis.definedChannels(gates), 0, "about.channels.transit");
                openSections(t);
            }
            case CONNECTION -> {
                var first = charts.first();
                var second = charts.second();
                fixings_ = activations(charts);
                var first_name = firstPerson();
                addRow(first.personality().positions(), 1, 1, first_name, "Personality", List.of("about.planets", "about.planets.personality"));
                addRow(first.design().positions(), 2, 1, first_name, "Design", List.of("about.planets.design"));
                chartSection(t, ".connection");
                personSection(t, "person.1", first_name, first);
                if (second != null) {
                    var second_name = secondPerson();
                    addRow(second.personality().positions(), 3, 2, second_name, "Personality", List.of("about.planets.personality"));
                    addRow(second.design().positions(), 4, 2, second_name, "Design", List.of("about.planets.design"));
                    personSection(t, "person.2", second_name, second);
                    var connection = Connection.of(first, second);
                    connectionSection(t, connection, null, List.of(), first_name, second_name);
                    connectionCentersSection(t, first, second, connection, null, Set.of(), first_name);
                } else {
                    var analysis = Analysis.of(first);
                    // the body graph is the first person's alone until the second is known
                    centersSection(t, analysis.definedCenters(), Set.of(), Set.of(), true);
                    channelsSection(t, analysis.definedChannels(), 0, "about.channels");
                }
                openSections(t);
            }
        }
        // last, once every item that relates to the planets is in the panel
        for (var row : rows_) {
            planetsSection(t, row);
        }
        // what the drawing says below the wheel, for the phones that show the wheel alone
        describe(t, chart, charts, fixings_, footer);
        t.setBlock("summary", "summary");
        c.print(t);
    }

    // the descriptions of the body graph and the rows depend on what the chart puts in them
    private void chartSection(Template t, String variant) {
        startSection(t);
        item(t, "wheel.zodiac", "Zodiac", "", more(LearnTopic.CHART, "Zodiac"), "wheel.zodiac");
        item(t, "wheel.planets", "Planets", "", more(LearnTopic.PLANETS, null), "wheel.planets");
        item(t, "wheel.gates", "Gates", "", more(LearnTopic.GATES, null), "wheel.gates");
        item(t, "wheel.bodygraph", "Body graph", "", more(LearnTopic.CHART, "Body graph"), "wheel.bodygraph" + variant);
        item(t, "wheel.rows", "Rows of planets", "", more(LearnTopic.CHART, "Rows of planets"), "wheel.rows" + variant);
        endGuide(t);
    }

    // the transits can define open centers, which the body graph shows defined
    private void birthSections(Template t, RaveChart chart, int personalityRow, int designRow, Set<Center> withTransits, Set<Center> byTransits,
                               List<Analysis.NamedChannel> completed) {
        var analysis = Analysis.of(chart);
        var type = analysis.type();
        var profile = analysis.profile();
        var cross = analysis.cross();
        startSection(t);
        item(t, "type", "Type", type.label_, more(LearnTopic.TYPES, type.label_), "about.type", "type." + type.name());
        var authority_center = analysis.authority().center_;
        item(t, "authority", authority_center == null ? List.of() : List.of(centerPart(authority_center)), "Authority", analysis.authority().label_, more(LearnTopic.AUTHORITIES, analysis.authority().label_), "about.authority", "authority." + analysis.authority().name());
        item(t, "profile", List.of(activation(personalityRow, Planet.SUN), activation(designRow, Planet.SUN)), "Profile", profile.name(), more(LearnTopic.PROFILES, null), "about.profile", "line." + profile.personalityLine(), "line." + profile.designLine());
        item(t, "definition", "Definition", analysis.definition().label_, more(LearnTopic.DEFINITION, analysis.definition().label_), "about.definition", "definition." + analysis.definition().name());
        item(t, "cross", List.of(activation(personalityRow, Planet.SUN), activation(personalityRow, Planet.EARTH), activation(designRow, Planet.SUN), activation(designRow, Planet.EARTH)), "Incarnation Cross", cross.title(), more(LearnTopic.PROFILES, cross.angle().label_), "about.cross", "angle." + cross.angle().name());
        endSection(t, "Overview", "about.overview");

        centersSection(t, analysis.definedCenters(), withTransits, byTransits, false);

        channelsSection(t, analysis.definedChannels(), completed.size(), "about.channels");

        startSection(t);
        var variables = Variables.of(chart);
        for (var variable : List.of(variables.determination(), variables.environment(), variables.motivation(), variables.perspective())) {
            var kind = variable.kind();
            item(t, "variable." + kind.name(), List.of(activation(kind.design_ ? designRow : personalityRow, kind.planet_)), variable.kind().label_, arrow(variable), more(LearnTopic.VARIABLES, variable.kind().label_),
                variableIntroductions(variable).toArray(String[]::new));
        }
        endSection(t, "Variables", "about.variables");
    }

    private static List<String> variableIntroductions(Variables.Variable variable) {
        var key = "variable." + variable.kind().name();
        var side = variable.left() ? ".left" : ".right";
        var keys = new ArrayList<>(List.of(key, key + ".color." + variable.color()));
        if (variable.kind().hasSides()) {
            keys.add(key + ".color." + variable.color() + side);
        }
        keys.add(key + side);
        return keys;
    }

    private void channelsSection(Template t, List<Analysis.NamedChannel> channels, int completed, String introduction) {
        startSection(t);
        item(t, "channels", "Channels", channelsCount(channels.size(), completed), more(LearnTopic.CHANNELS, null), introduction);
        for (var channel : channels) {
            channelItem(t, channel, "");
        }
        endSection(t, "Channels", introduction);
    }

    // the centers of one person, the birth chart's own, or the ones the transits define for now
    // the transits can define a center on their own, or complete a channel with the gates of the birth chart
    private void centersSection(Template t, Set<Center> defined, Set<Center> withTransits, Set<Center> byTransits, boolean summed) {
        startSection(t);
        if (summed) {
            item(t, "centers", "Defined centers", centerNames(defined), more(LearnTopic.CENTERS, null), "about.centers");
        }
        for (var center : Center.values()) {
            var is_defined = defined.contains(center);
            var key = "center." + center.name() + (is_defined ? ".defined" : ".open");
            if (!is_defined && byTransits.contains(center)) {
                centerItem(t, center, "Defined now", more(LearnTopic.CENTERS, centerName(center)),
                    "The birth chart has the " + centerName(center) + " open, and the transits define it on their own for as long as they last.",
                    Descriptions.of("center." + center.name() + ".transit.defined"), Descriptions.of(key));
            } else if (!is_defined && withTransits.contains(center)) {
                centerItem(t, center, "Defined now", more(LearnTopic.TRANSITS, "Completed channels"), Descriptions.of("about.transits.center"), Descriptions.of(key));
            } else {
                centerItem(t, center, is_defined ? "Defined" : "Open", more(LearnTopic.CENTERS, centerName(center)), Descriptions.of(key));
            }
        }
        endSection(t, "Centers", "about.centers");
    }

    // the centers that the planets of a moment define for everyone
    private void transitCentersSection(Template t, Set<Center> defined) {
        startSection(t);
        for (var center : Center.values()) {
            var is_defined = defined.contains(center);
            centerItem(t, center, is_defined ? "Defined" : "Open", more(LearnTopic.CENTERS, centerName(center)),
                Descriptions.of("center." + center.name() + ".transit" + (is_defined ? ".defined" : ".open")));
        }
        endSection(t, "Centers", "about.transits.centers");
    }

    // the centers of two people, who each have them defined or open, and can define them together or with the transits,
    // which can define a center on their own or complete a channel with the gates of the people
    private void connectionCentersSection(Template t, RaveChart first, RaveChart second, Connection connection, Set<Center> withTransits, Set<Center> byTransits,
                                          String firstName) {
        var first_defined = Analysis.of(first).definedCenters();
        var second_defined = Analysis.of(second).definedCenters();
        var neither = "Neither " + called(1, false) + " nor " + called(2, false) + " has the ";
        startSection(t);
        for (var center : Center.values()) {
            var name = centerName(center);
            var by_first = first_defined.contains(center);
            var by_second = second_defined.contains(center);
            String value;
            String said;
            var key = "center." + center.name() + ".connection.defined";
            if (by_first && by_second) {
                value = "Defined by both";
                said = called(1, true) + " and " + called(2, false) + " both have the " + name + " defined, so neither takes in the energy of the other there.";
            } else if (by_first || by_second) {
                var owner = by_first ? 1 : 2;
                var other = by_first ? 2 : 1;
                value = "Defined by " + (by_first ? firstName : secondPerson());
                said = called(owner, true) + " has the " + name + " defined and " + called(other, false) + " has it open, so " + called(other, false) +
                       " takes in and amplifies the energy of " + called(owner, false) + " there while they're together.";
            } else if (connection.definedCenters().contains(center)) {
                value = "Defined together";
                said = neither + name + " defined alone, but together they complete a channel that defines it.";
            } else if (withTransits != null && byTransits.contains(center)) {
                // the energy that the transits bring on their own is the one they bring everyone
                value = "Defined now";
                said = neither + name + " defined, alone or together, but the transits define it on their own for as long as they last.";
                key = "center." + center.name() + ".transit.defined";
            } else if (withTransits != null && withTransits.contains(center)) {
                // like a center that the transits define with the gates of a birth chart, it's open in the connection itself
                value = "Defined now";
                said = neither + name + " defined, alone or together, but the planets of the moment complete a channel with their gates that defines it for as long as the transits last.";
                key = "center." + center.name() + ".connection.open";
            } else {
                value = "Open";
                said = neither + name + " defined, and they don't define it together.";
                key = "center." + center.name() + ".connection.open";
            }
            centerItem(t, center, value, more(LearnTopic.CENTERS, name), said, Descriptions.of(key));
        }
        endSection(t, "Centers", withTransits == null ? "about.connection.centers" : "about.transits.connection.centers");
    }

    // a center as the body graph shows it, with the channels that define it and the gates activated in it
    private void centerItem(Template t, Center center, String value, More more, String... texts) {
        t.setValue("paragraphs", "");
        for (var text : texts) {
            paragraph(t, text);
        }
        var channels = drawnChannels().stream().filter(channel -> Analysis.centers(channel).contains(center)).map(WheelExplore::channelName).toList();
        var gates = drawnGates().stream().filter(gate -> Analysis.center(gate) == center).sorted().map(this::activated).toList();
        var said = new ArrayList<String>();
        if (!channels.isEmpty()) {
            said.add("It's defined by the " + (channels.size() == 1 ? "channel" : "channels") + " of " + listed(channels) + ".");
        }
        if (gates.isEmpty()) {
            said.add("None of its gates are activated.");
        } else {
            said.addAll(gates);
            if (channels.isEmpty()) {
                said.add(gates.size() == 1 ? "It doesn't complete a channel." : "None of them complete a channel.");
            }
        }
        paragraph(t, String.join(" ", said));
        ExplorePanel.more(t, more);
        addItem(t, centerPart(center), centerRelated(center), centerName(center), value);
    }

    // the channels with one gate activated, and the gates that aren't, which the body graph and the wheel show without color
    private void openSections(Template t) {
        var gates = drawnGates();
        startSection(t);
        var hanging = 0;
        for (var channel : Analysis.allChannels()) {
            var has1 = gates.contains(channel.gate1());
            var has2 = gates.contains(channel.gate2());
            if (has1 == has2) {
                continue;
            }
            var gate = has1 ? channel.gate1() : channel.gate2();
            var missing = has1 ? channel.gate2() : channel.gate1();
            t.setValue("paragraphs", "");
            paragraph(t, activated(gate) + " Gate " + missing + ", " + GateNames.of(missing).name() + ", isn't activated, so the channel isn't defined.");
            paragraph(t, connects(channel));
            paragraph(t, Descriptions.of("channel." + channel.key()));
            var circuit = Circuit.of(channel);
            labeled(t, "Circuit", Descriptions.of("circuit." + circuit.name()));
            ExplorePanel.more(t, more(LearnTopic.CHANNELS, channel.toString()));
            ExplorePanel.more(t, More.of(context_, site, LearnTopic.CHANNELS, circuit.label_, circuit.label_ + " in Learn"));
            var related = new ArrayList<String>();
            Analysis.centers(channel).forEach(center -> related.add(centerPart(center)));
            related.addAll(planetsIn(gate));
            addItem(t, channelPart(channel), related, channel.toString(), "Gate " + gate + " only");
            ++hanging;
        }
        if (hanging > 0) {
            endSection(t, "Channels with one gate", "about.channels.hanging");
        }

        startSection(t);
        var open = 0;
        for (var gate = 1; gate <= 64; ++gate) {
            if (gates.contains(gate)) {
                continue;
            }
            t.setValue("paragraphs", "");
            // Chiron is drawn in the gates too, but it doesn't activate them
            paragraph(t, "No planet of this chart activates gate " + gate + (planetsIn(gate).isEmpty() ? "." : ". Chiron is in it, but Chiron doesn't activate gates."));
            gateParagraphs(t, gate);
            ExplorePanel.more(t, more(LearnTopic.GATES, gateTitle(gate)));
            var related = new ArrayList<>(gateRelated(gate));
            addItem(t, "gate." + gate, related, gateTitle(gate), "Not activated");
            ++open;
        }
        if (open > 0) {
            endSection(t, "Gates that aren't activated", "about.gates.open");
        }
    }

    // the gates that the planets of every row activate, as the body graph shows them, Chiron doesn't activate gates
    private Set<Integer> drawnGates() {
        var gates = new TreeSet<Integer>();
        for (var row : rows_) {
            row.positions().stream().filter(position -> position.planet() != Planet.CHIRON).forEach(position -> gates.add(position.gateNumber()));
        }
        return gates;
    }

    private List<Analysis.NamedChannel> drawnChannels() {
        return Analysis.definedChannels(drawnGates());
    }

    // a gate and the planets that activate it, in the order of the rows, with each person named once, and not at all when the chart has only one
    private String activated(int gate) {
        var people = rows_.stream().mapToInt(Row::person).max().orElse(0);
        var by_person = new LinkedHashMap<Integer, List<String>>();
        var names = new HashMap<Integer, String>();
        for (var row : rows_) {
            // by the row's person rather than their name, which both people can have
            var who = people < 2 ? 0 : row.person();
            row.positions().stream().filter(position -> position.gateNumber() == gate && position.planet() != Planet.CHIRON)
                .sorted(Comparator.comparing(Position::planet))
                .forEach(position -> by_person.computeIfAbsent(who, _ -> new ArrayList<>()).add(row.planet(position.planet())));
            if (who != 0) {
                names.put(who, called(who, false));
            }
        }
        var groups = by_person.entrySet().stream().map(entry -> listed(entry.getValue()) + (entry.getKey() == 0 ? "" : " of " + names.get(entry.getKey()))).toList();
        // "by the Sun and the Moon, and by ..." keeps the groups apart when the one before the last has several planets
        var several = by_person.size() > 1 && List.copyOf(by_person.values()).get(by_person.size() - 2).size() > 1;
        return "Gate " + gate + ", " + GateNames.of(gate).name() + ", is activated by " + listed(groups, "by ").replace(" and by ", several ? ", and by " : " and by ") + ".";
    }

    private static String channelName(Analysis.NamedChannel channel) {
        return channel.name() + " (" + channel.key() + ")";
    }

    private static String listed(List<String> each) {
        return listed(each, "");
    }

    // with a word before each item after the first, "by A, by B and by C"
    private static String listed(List<String> each, String before) {
        return each.size() == 1 ? each.getFirst() :
            String.join(", " + before, each.subList(0, each.size() - 1)) + " and " + before + each.getLast();
    }

    // a person of a connection within a sentence, 1 or 2, at its start or not, "the first person" when they have no name or
    // when both have the same one
    private String called(int person, boolean start) {
        var named = person == 1 ? firstPerson() : secondPerson();
        if (hasName(person == 1 ? name : secondName) && !firstPerson().equals(secondPerson())) {
            return named;
        }
        return (start ? "The " : "the ") + (person == 1 ? "first" : "second") + " person";
    }

    // a person in a connection chart, summed up as in the row below the chart
    private void personSection(Template t, String part, String name, RaveChart chart) {
        var analysis = Analysis.of(chart);
        var profile = analysis.profile();
        startSection(t);
        t.setValue("paragraphs", "");
        labeled(t, "Type", Descriptions.of("type." + analysis.type().name()));
        labeled(t, "Authority", Descriptions.of("authority." + analysis.authority().name()));
        labeled(t, "Personality line", Descriptions.of("line." + profile.personalityLine()));
        labeled(t, "Design line", Descriptions.of("line." + profile.designLine()));
        ExplorePanel.more(t, more(LearnTopic.TYPES, analysis.type().label_));
        ExplorePanel.more(t, more(LearnTopic.AUTHORITIES, analysis.authority().label_));
        ExplorePanel.more(t, more(LearnTopic.PROFILES, null));
        addItem(t, part, List.of(), name, analysis.type().label_ + ", " + analysis.authority().label_ + " Authority, " + profile.lines() + " Profile");
        endSection(t, name, "about.person");
    }

    // the defined centers as the body graph shows them, with the transits when it has them
    private void connectionSection(Template t, Connection connection, Set<Center> withTransits, List<Analysis.NamedChannel> completed, String firstName, String secondName) {
        startSection(t);
        if (withTransits == null) {
            item(t, "centers", "Defined centers", connection.definedCenters().size() + " of 9", more(LearnTopic.CONNECTIONS, "Defined centers"), "about.connection.centers");
        } else {
            item(t, "centers", "Defined centers", withTransits.size() + " of 9", more(LearnTopic.TRANSITS, "Defined centers of two people"), "about.transits.connection.centers");
        }
        var channels = connection.electromagnetic().size() + connection.companionship().size() + connection.dominance().size() + connection.compromise().size();
        item(t, "channels", "Channels", channelsCount(channels, completed.size()), more(LearnTopic.CHANNELS, null), "about.channels");
        item(t, "connection.electromagnetic", "Electromagnetic", count(connection.electromagnetic().size(), "channel"), more(LearnTopic.CONNECTIONS, "Electromagnetic"), "connection.electromagnetic");
        item(t, "connection.companionship", "Companionship", count(connection.companionship().size(), "channel"), more(LearnTopic.CONNECTIONS, "Companionship"), "connection.companionship");
        item(t, "connection.dominance", "Dominance", count(connection.dominance().size(), "channel"), more(LearnTopic.CONNECTIONS, "Dominance"), "connection.dominance");
        item(t, "connection.compromise", "Compromise", count(connection.compromise().size(), "channel"), more(LearnTopic.CONNECTIONS, "Compromise"), "connection.compromise");
        for (var channel : connection.electromagnetic()) {
            channelItem(t, channel, "Electromagnetic");
        }
        for (var channel : connection.companionship()) {
            channelItem(t, channel, "Companionship");
        }
        // named after the person with the whole channel, as below the chart
        for (var owned : connection.dominance()) {
            channelItem(t, owned.channel(), "Dominance (" + owned.ownerName(firstName, secondName) + ")");
        }
        for (var owned : connection.compromise()) {
            channelItem(t, owned.channel(), "Compromise (" + owned.ownerName(firstName, secondName) + ")");
        }
        endSection(t, "Connection", "about.connection");
    }

    // the planets of one row below the wheel, with the gate and line each one is in
    private void planetsSection(Template t, Row row) {
        startSection(t);
        // in the order of the rows below the wheel
        for (var position : row.positions().stream().sorted(Comparator.comparing(Position::planet)).toList()) {
            var gate = position.gateNumber();
            var line = position.gateLine();
            t.setValue("paragraphs", "");
            if (row.transit() && position.planet() != Planet.CHIRON) {
                paragraph(t, Descriptions.of("transit.planet"));
                paragraph(t, stay(position));
            }
            paragraph(t, planetTheme(position.planet()));
            gateParagraphs(t, gate);
            paragraph(t, Descriptions.of("gate.line." + line));
            var fixed = fixedLine(row.number(), position);
            if (fixed != null && fixed.isExalted()) {
                paragraph(t, Descriptions.of("fixing.exalted"));
            }
            if (fixed != null && fixed.isInDetriment()) {
                paragraph(t, Descriptions.of("fixing.detriment"));
            }
            if (fixed != null && (fixed.isExaltedOnlyByOther() || fixed.isInDetrimentOnlyByOther())) {
                paragraph(t, Descriptions.of("fixing.other"));
            }
            ExplorePanel.more(t, more(LearnTopic.GATES, gateTitle(gate)));
            ExplorePanel.more(t, More.of(context_, site, LearnTopic.PLANETS, planetName(position.planet()), planetName(position.planet()) + " in Learn"));
            if (fixed != null && (fixed.isExalted() || fixed.isInDetriment())) {
                var triangles = fixed.isExaltedOnlyByOther() || fixed.isInDetrimentOnlyByOther() ? "Outlined triangles" : "Exaltation and detriment";
                ExplorePanel.more(t, More.of(context_, site, LearnTopic.CHART, triangles, triangles + " in Learn"));
            }
            addItem(t, activation(row.number(), position.planet()), gateRelated(gate), row.label(), planetName(position.planet()),
                gate + "." + line + triangles(fixed) + " " + GateNames.of(gate).name());
        }
        endSectionIntroducedBy(t, row.label() + " planets", row.introductions());
    }

    // the theme of a planet, which its section of the Learn page of the planets describes further, all of it for
    // Chiron, which isn't one of the planets of a chart
    private static String planetTheme(Planet planet) {
        var theme = Descriptions.of("planet." + planet.name());
        return planet == Planet.CHIRON ? theme + " " + Descriptions.of("planet.CHIRON.more") : theme;
    }

    // the line a planet activates, which Chiron never does
    private ActivatedLine fixedLine(int row, Position position) {
        var lines = fixings_.get(row - 1).activatedGateLines(position.gateNumber());
        return position.planet() == Planet.CHIRON || lines == null ? null : lines.activatedLine(position.gateLine());
    }

    // as the rows below the wheel draw them, outlined when only another chart fixes the line
    private static String triangles(ActivatedLine line) {
        if (line == null) {
            return "";
        }
        return (line.isExalted() ? line.isExaltedOnlyByOther() ? "\u25B3" : "\u25B2" : "") +
               (line.isInDetriment() ? line.isInDetrimentOnlyByOther() ? "\u25BD" : "\u25BC" : "");
    }

    private void channelItem(Template t, Analysis.NamedChannel channel, String value) {
        t.setValue("paragraphs", "");
        paragraph(t, connects(channel));
        paragraph(t, Descriptions.of("channel." + channel.key()));
        var circuit = Circuit.of(channel);
        labeled(t, "Circuit", Descriptions.of("circuit." + circuit.name()));
        ExplorePanel.more(t, more(LearnTopic.CHANNELS, channel.toString()));
        ExplorePanel.more(t, More.of(context_, site, LearnTopic.CHANNELS, circuit.label_, circuit.label_ + " in Learn"));
        addItem(t, channelPart(channel), channelRelated(channel), channel.toString(), value);
    }

    private void completedSection(Template t, List<Analysis.NamedChannel> completed, String learnSection, String description) {
        startSection(t);
        item(t, "transits", "Completed now", count(completed.size(), "channel"), more(LearnTopic.TRANSITS, learnSection), "about.transits", description);
        for (var channel : completed) {
            channelItem(t, channel, "With the transits");
        }
        endSection(t, "Transits", "about.transits");
    }

    // the next time each planet of the transits completes a channel with the birth chart, on the
    // calendar of the transit city
    private void upcomingSection(Template t, RaveChart birth) {
        startSection(t);
        var zone = momentLocation_.getZone();
        // the tables end before a year has passed near their end
        var tables_end = Ephemeris.end().atZone(zone);
        var cut = momentUtc_.toInstant().plus(UPCOMING_WITHIN).isAfter(Ephemeris.end());
        for (var planet : Upcoming.planets()) {
            var name = planetName(planet);
            var found = Upcoming.next(planet, birth, momentUtc_.toInstant(), UPCOMING_WITHIN);
            t.setValue("paragraphs", "");
            if (found.isEmpty()) {
                paragraph(t, named(planet) + " doesn't move into a gate that completes a channel with the birth chart " +
                             (cut ? "before the tables of the planets end on " + DAY_FORMAT.format(tables_end) + "." : "within the next year."));
                addItem(t, "upcoming." + planet.name(), List.of(activation(1, planet)), name, cut ? "None before " + DAY_FORMAT.format(tables_end) : "None in the next year");
                continue;
            }
            var completion = found.get();
            var channels = completion.channels().stream().map(channel -> channel.name() + " (" + channel.key() + ")").toList();
            var listed = channels.size() == 1 ? "the channel of " + channels.getFirst() :
                "the channels of " + String.join(", ", channels.subList(0, channels.size() - 1)) + " and " + channels.getLast();
            paragraph(t, named(planet) + " moves into gate " + completion.gate() + ", " + GateNames.of(completion.gate()).name() + ", on " + SENTENCE_FORMAT.format(completion.start().atZone(zone)) +
                         ", completing " + listed + " with the birth chart, and " + (completion.end().equals(Ephemeris.end()) ?
                             "is still there when the tables of the planets end on " : "stays there until ") + SENTENCE_FORMAT.format(completion.end().atZone(zone)) + ".");
            t.setValue("moment", HdPage.FIELD_FORMAT.format(completion.start().atZone(zone)));
            t.appendBlock("paragraphs", "moment-paragraph");
            ExplorePanel.more(t, more(LearnTopic.TRANSITS, "Coming up"));
            var related = new ArrayList<String>();
            related.add(activation(1, planet));
            completion.channels().forEach(channel -> related.add(channelPart(channel)));
            addItem(t, "upcoming." + planet.name(), related, name,
                DAY_FORMAT.format(completion.start().atZone(zone)) + ", " + String.join(", ", completion.channels().stream().map(Object::toString).toList()));
        }
        endSection(t, "Coming up", "about.upcoming");
    }

    // how long a planet of the transits stays in its gate and its line, on the calendar of the transit city
    private String stay(Position position) {
        var planet = position.planet();
        var moment = momentUtc_.toInstant();
        var gate = Upcoming.gateStay(planet, moment);
        var line = Upcoming.lineStay(planet, moment);
        return named(planet) + " is in gate " + position.gateNumber() + " " + from(gate) + " " + until(gate) +
               ". It's in line " + position.gateLine() + " " + from(line) + " " + until(line) + ".";
    }

    private String from(Upcoming.Stay stay) {
        return stay.start().equals(Ephemeris.start()) ?
            "from before the tables of the planets begin on " + DAY_FORMAT.format(stay.start().atZone(momentLocation_.getZone())) :
            "from " + SENTENCE_FORMAT.format(stay.start().atZone(momentLocation_.getZone()));
    }

    private String until(Upcoming.Stay stay) {
        return stay.end().equals(Ephemeris.end()) ?
            "until after the tables of the planets end on " + DAY_FORMAT.format(stay.end().atZone(momentLocation_.getZone())) :
            "until " + SENTENCE_FORMAT.format(stay.end().atZone(momentLocation_.getZone()));
    }

    // how far the birth time can be off with each part of the chart staying as it is
    private void birthTimeSection(Template t) {
        startSection(t);
        var birth = momentUtc_.toInstant();
        var ranges = BirthTime.ranges(birth, BIRTH_TIME_WITHIN);
        var current = BirthTime.Moment.of(birth);
        t.setValueEncoded("axis-earlier", hours(BIRTH_TIME_WITHIN) + " earlier");
        t.setValueEncoded("axis-birth", clock(birth));
        t.setValueEncoded("axis-later", hours(BIRTH_TIME_WITHIN) + " later");
        t.appendBlock("items", "timeline-axis");
        for (var entry : ranges.entrySet()) {
            var part = entry.getKey();
            var range = entry.getValue();
            t.setValue("paragraphs", "");
            var stays = stays(part, current);
            var related = new ArrayList<>(birthTimeParts(part));
            if (range.earlier(birth).equals(BIRTH_TIME_WITHIN) && range.later(birth).equals(BIRTH_TIME_WITHIN) && range.before() == null && range.after() == null) {
                paragraph(t, stays + " for any birth within " + hours(BIRTH_TIME_WITHIN) + " before and after, from " + clock(range.first()) + " to " + clock(range.last()) + ".");
                ExplorePanel.more(t, more(LearnTopic.CHART, "Birth time"));
                addItem(t, "birthtime." + part.name(), related, null, birthTimeLabel(part), "At least " + hours(BIRTH_TIME_WITHIN) + " before and after", timeline(t, range, birth));
                continue;
            }
            paragraph(t, stays + " for a birth from " + clock(range.first()) + " to " + clock(range.last()) + ".");
            for (var earlier : List.of(true, false)) {
                var other = earlier ? range.before() : range.after();
                if (other == null) {
                    paragraph(t, unchanged(earlier, earlier ? range.earlier(birth) : range.later(birth)));
                    continue;
                }
                var changes = changes(part, current, other);
                paragraph(t, "With a birth at " + clock(other.time()) + ", " + String.join(" and ", changes.keySet()) + ".");
                changes.values().forEach(related::addAll);
            }
            ExplorePanel.more(t, more(LearnTopic.CHART, "Birth time"));
            addItem(t, "birthtime." + part.name(), related, null, birthTimeLabel(part),
                Widget.capitalized(margin(range.earlier(birth), range.before() == null) + " earlier, " + margin(range.later(birth), range.after() == null) + " later"),
                timeline(t, range, birth));
        }
        endSection(t, "Birth time", "about.birthtime");
    }

    // a side without a change, which the tables of the planets can cut short
    private static String unchanged(boolean earlier, Duration checked) {
        var born = earlier ? "With an earlier birth" : "With a later birth";
        if (checked.equals(BIRTH_TIME_WITHIN)) {
            return born + ", it stays the same for at least " + hours(BIRTH_TIME_WITHIN) + ".";
        }
        var tables = "the tables of the planets " + (earlier ? "begin" : "end");
        return checked.isZero() ? Widget.capitalized(tables) + " at this birth." :
            born + ", it stays the same until " + tables + ", " + hours(checked) + " " + (earlier ? "earlier" : "later") + ".";
    }

    // a bar of the range on the time looked at, with the birth in the middle
    private static String timeline(Template t, BirthTime.Range range, Instant birth) {
        double whole = BIRTH_TIME_WITHIN.multipliedBy(2).toMinutes();
        var start = BIRTH_TIME_WITHIN.toMinutes() - range.earlier(birth).toMinutes();
        var length = range.earlier(birth).toMinutes() + range.later(birth).toMinutes();
        t.setValue("timeline-left", String.format(Locale.ROOT, "%.2f", 100 * start / whole));
        t.setValue("timeline-width", String.format(Locale.ROOT, "%.2f", 100 * length / whole));
        return t.getBlock("timeline");
    }

    // the parts of the chart that a part of the birth time is about
    private static List<String> birthTimeParts(BirthTime.Part part) {
        return switch (part) {
            case TYPE -> List.of("type");
            case AUTHORITY -> List.of("authority");
            case PROFILE -> List.of("profile");
            case DEFINITION -> List.of("definition");
            case CROSS -> List.of("cross");
            case CHANNELS -> List.of("channels");
            case VARIABLES -> Arrays.stream(Variables.Kind.values()).map(kind -> "variable." + kind.name()).toList();
            case ACTIVATIONS -> List.of();
        };
    }

    private static String birthTimeLabel(BirthTime.Part part) {
        return switch (part) {
            case TYPE -> "Type";
            case AUTHORITY -> "Authority";
            case PROFILE -> "Profile";
            case DEFINITION -> "Definition";
            case CROSS -> "Incarnation Cross";
            case CHANNELS -> "Channels";
            case VARIABLES -> "Variables";
            case ACTIVATIONS -> "Gates and lines";
        };
    }

    private static String stays(BirthTime.Part part, BirthTime.Moment moment) {
        var a = moment.analysis();
        return switch (part) {
            case TYPE -> "The Type, " + a.type().label_ + ", stays the same";
            case AUTHORITY -> "The Authority, " + a.authority().label_ + ", stays the same";
            case PROFILE -> "The Profile, " + a.profile().lines() + ", stays the same";
            case DEFINITION -> "The Definition, " + a.definition().label_ + ", stays the same";
            case CROSS -> "The Incarnation Cross, the " + a.cross().title() + ", stays the same";
            case CHANNELS -> "The defined channels stay the same";
            case VARIABLES -> "The colors and arrows of the Variables stay the same";
            case ACTIVATIONS -> "Every planet stays in its gate and line";
        };
    }

    // what a part would be at another moment, with the parts of the chart it's about
    private static Map<String, List<String>> changes(BirthTime.Part part, BirthTime.Moment current, BirthTime.Moment other) {
        var a = other.analysis();
        var changes = new LinkedHashMap<String, List<String>>();
        switch (part) {
            case TYPE -> changes.put("the Type would be " + a.type().label_, List.of("type"));
            case AUTHORITY -> changes.put("the Authority would be " + a.authority().label_, List.of("authority"));
            case PROFILE -> changes.put("the Profile would be " + a.profile().lines(), List.of("profile"));
            case DEFINITION -> changes.put("the Definition would be " + a.definition().label_, List.of("definition"));
            case CROSS -> changes.put("the Incarnation Cross would be the " + a.cross().title(), List.of("cross"));
            case CHANNELS -> {
                var now = current.analysis().definedChannels();
                for (var channel : a.definedChannels()) {
                    if (!now.contains(channel)) {
                        changes.put("the channel of " + channel.name() + " (" + channel.key() + ") would be defined too", List.of());
                    }
                }
                for (var channel : now) {
                    if (!a.definedChannels().contains(channel)) {
                        changes.put("the channel of " + channel.name() + " (" + channel.key() + ") wouldn't be defined", List.of(channelPart(channel)));
                    }
                }
            }
            case VARIABLES -> {
                for (var i = 0; i < other.variables().size(); ++i) {
                    var variable = other.variables().get(i);
                    var was = current.variables().get(i);
                    if (variable.color() != was.color() || variable.left() != was.left()) {
                        changes.put("the " + variable.kind().label_ + " would be " + arrow(variable), List.of("variable." + variable.kind().name()));
                    }
                }
            }
            case ACTIVATIONS -> {
                var rows = List.of(current.chart().personality(), current.chart().design());
                var others = List.of(other.chart().personality(), other.chart().design());
                for (var row = 0; row < rows.size(); ++row) {
                    for (var position : others.get(row).positions()) {
                        var was = Analysis.find(rows.get(row).positions(), position.planet());
                        if (position.planet() != Planet.CHIRON && (was.gateNumber() != position.gateNumber() || was.gateLine() != position.gateLine())) {
                            changes.put("the " + (row == 0 ? "Personality " : "Design ") + planetName(position.planet()) + " would be in " +
                                        position.gateNumber() + "." + position.gateLine(), List.of(activation(row + 1, position.planet())));
                        }
                    }
                }
            }
        }
        return changes;
    }

    // a time of birth on the calendar of the birth city, with its day when it's another one
    private String clock(Instant time) {
        var local = time.atZone(momentLocation_.getZone());
        return (local.toLocalDate().equals(momentLocation_.toLocalDate()) ? CLOCK_FORMAT : DAY_CLOCK_FORMAT).format(local);
    }

    private static String margin(Duration duration, boolean atLeast) {
        if (duration.isZero()) {
            return "not a minute";
        }
        return (atLeast ? "at least " : "") + hours(duration);
    }

    private static String hours(Duration duration) {
        var hours = duration.toHours();
        var minutes = duration.toMinutesPart();
        if (hours == 0) {
            return minutes + " min";
        }
        return hours + (hours == 1 ? " hour" : " hours") + (minutes == 0 ? "" : " " + minutes + " min");
    }


    // the Sun, the Earth, the Moon and the Nodes, but Mercury, as a sentence starts with them
    private static final Set<Planet> NAMED_WITH_THE = EnumSet.of(Planet.SUN, Planet.EARTH, Planet.MOON, Planet.NORTH_NODE, Planet.SOUTH_NODE);

    private static String named(Planet planet) {
        return NAMED_WITH_THE.contains(planet) ? "The " + planetName(planet) : planetName(planet);
    }

    // the turning points of the birth, on the calendar of the transit city
    private void cyclesSection(Template t) {
        startSection(t);
        var birth_zone = secondMomentLocation_.getZone();
        for (var cycle : Cycle.values()) {
            var value = cycle.moment(secondMomentUtc_.toInstant())
                .map(moment -> DAY_FORMAT.format(CycleTime.firstMinute(moment, momentLocation_.getZone())) + ", age " +
                               Period.between(secondMomentLocation_.toLocalDate(), CycleTime.firstMinute(moment, birth_zone).toLocalDate()).getYears())
                .orElse("After " + Ephemeris.end().atZone(ZoneOffset.UTC).getYear());
            item(t, "cycle." + cycle.name(), cycle.label_, value, more(LearnTopic.TRANSITS, cycle.label_), "cycle." + cycle.name());
        }
        endSectionIntroducedBy(t, "Cycles", List.of("about.cycles", "about.cycles.buttons"));
    }

    // the row numbers are the ones the wheel gives the rows, named after the row so that the card
    // of a tap says which one it is
    private void addRow(List<Position> positions, int number, int person, String name, String side, List<String> introductions) {
        addRow(new Row(positions, number, person, name, side, introductions, false));
    }

    private void addTransitRow(List<Position> positions) {
        addRow(new Row(positions, 1, 0, null, "Transit", List.of("about.planets", "transit.planet"), true));
    }

    private void addRow(Row row) {
        var positions = row.positions();
        var number = row.number();
        rows_.add(row);
        for (var position : positions) {
            planetsByGate_.computeIfAbsent(position.gateNumber(), _ -> new ArrayList<>()).add(activation(number, position.planet()));
        }
    }

    private static String activation(int row, Planet planet) {
        return "activation." + row + "." + planet.name();
    }

    private static String centerPart(Center center) {
        return "center." + center.name();
    }

    private static String channelPart(Analysis.NamedChannel channel) {
        return "channel." + channel.key();
    }

    private List<String> planetsIn(int gate) {
        return planetsByGate_.getOrDefault(gate, List.of());
    }

    // a planet's gate is in a center, at one end of channels, and can hold other planets
    private List<String> gateRelated(int gate) {
        var related = new ArrayList<String>();
        related.add(centerPart(Analysis.center(gate)));
        Analysis.channels(gate).forEach(channel -> related.add(channelPart(channel)));
        related.addAll(planetsIn(gate));
        return related;
    }

    private List<String> channelRelated(Analysis.NamedChannel channel) {
        var related = new ArrayList<String>();
        Analysis.centers(channel).forEach(center -> related.add(centerPart(center)));
        related.addAll(planetsIn(channel.gate1()));
        related.addAll(planetsIn(channel.gate2()));
        return related;
    }

    private List<String> centerRelated(Center center) {
        var related = new ArrayList<String>();
        Analysis.allChannels().stream().filter(channel -> Analysis.centers(channel).contains(center)).forEach(channel -> related.add(channelPart(channel)));
        for (var gate = 1; gate <= 64; ++gate) {
            if (Analysis.center(gate) == center) {
                related.addAll(planetsIn(gate));
            }
        }
        return related;
    }

    // every channel that the body graph shows, with the ones the transits complete
    private static String channelsCount(int defined, int completed) {
        if (defined + completed == 0) {
            return "None defined";
        }
        return count(defined + completed, "channel") + " defined" + (completed == 0 ? "" : ", " + completed + " of them completed now");
    }

    private static String count(int count, String noun) {
        return count + " " + noun + (count == 1 ? "" : "s");
    }

    private static String centerNames(Set<Center> centers) {
        if (centers.isEmpty()) {
            return "None";
        }
        return String.join(", ", centers.stream().map(ExplorePanel::centerName).toList());
    }

}
